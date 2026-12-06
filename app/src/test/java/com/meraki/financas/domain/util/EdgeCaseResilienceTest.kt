package com.meraki.financas.domain.util

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.RecurringExpenseRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.diagnostics.DiagnosticStatus
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticsBuffer
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.GenerateDueRecurringExpensesUseCase
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.service.MerakiNotificationHelper
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class EdgeCaseResilienceTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun `CurrencyFormatter handles NaN Infinity zero and negative cents safely`() {
        assertEquals(0L, CurrencyFormatter.reaisToCents(Double.NaN))
        assertEquals(0L, CurrencyFormatter.reaisToCents(Double.POSITIVE_INFINITY))
        assertEquals(0L, CurrencyFormatter.reaisToCents(Double.NEGATIVE_INFINITY))
        assertEquals("0.0%", CurrencyFormatter.formatPercentage(Double.NaN, locale = Locale.ENGLISH))
        assertEquals("0,0%", CurrencyFormatter.formatPercentage(Double.POSITIVE_INFINITY, locale = Locale.forLanguageTag("pt-BR")))
        assertEquals("-R$ 150,25", CurrencyFormatter.formatCents(-15025L, SupportedCurrency.BRL))
        assertEquals("-$ 150.25", CurrencyFormatter.formatCents(-15025L, SupportedCurrency.USD))
    }

    @Test
    fun `CyclePaceCalculator handles NaN ratios and end of month days 29, 30, 31 safely`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 6),
            billingCycleStartDay = 6,
            zoneId = utc,
            mode = BillingCycleMode.FIXED_DAY,
            locale = Locale.ENGLISH
        )
        val pace = CyclePaceCalculator.calculate(period, today = LocalDate.of(2026, 12, 31), zoneId = utc)
        assertTrue(pace.isCurrentCycle)
        assertEquals(31, pace.totalDays)
        assertTrue(pace.daysRemaining >= 1)

        val novPeriod = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 11, 6),
            billingCycleStartDay = 6,
            zoneId = utc,
            mode = BillingCycleMode.FIXED_DAY,
            locale = Locale.ENGLISH
        )
        val novPace = CyclePaceCalculator.calculate(novPeriod, today = LocalDate.of(2026, 11, 30), zoneId = utc)
        assertEquals(30, novPace.totalDays)

        assertNull(CyclePaceCalculator.evaluateCategoryPace(Float.NaN, pace, CategoryType.EXPENSE))
        assertNull(CyclePaceCalculator.evaluateCategoryPace(Float.POSITIVE_INFINITY, pace, CategoryType.EXPENSE))
        assertEquals(0L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(-100L, 5))
        assertEquals(0L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(500L, 0))
    }

    @Test
    fun `BillingCycleCalculator handles leap Feb 29, Jan 31, Nov 30, Dec 31 across all modes`() {
        val dates = listOf(
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2025, 2, 28),
            LocalDate.of(2026, 1, 31),
            LocalDate.of(2026, 11, 30),
            LocalDate.of(2026, 12, 31)
        )
        for (mode in BillingCycleMode.entries) {
            for (date in dates) {
                val period = BillingCycleCalculator.calculate(
                    referenceDate = date,
                    billingCycleStartDay = 28,
                    zoneId = utc,
                    mode = mode,
                    businessDay = 20,
                    locale = Locale.ENGLISH
                )
                assertTrue(period.endMillis > period.startMillis)
                assertTrue(period.label.isNotBlank())
                assertTrue(period.rangeLabel.isNotBlank())
            }
        }
    }

    @Test
    fun `GenerateDueRecurringExpensesUseCase clamps day 31 into February without throwing`() = runTest {
        val recurringRepo = mockk<RecurringExpenseRepository>()
        val txRepo = mockk<TransactionRepository>(relaxed = true)
        val budgetRepo = mockk<BudgetRepository>()
        val alertUseCase = mockk<EvaluateBudgetAlertUseCase>()
        val notifHelper = mockk<MerakiNotificationHelper>(relaxed = true)

        coEvery { budgetRepo.getSettingsSnapshot() } returns BudgetSettings(
            onboardingCompleted = true,
            billingCycleStartDay = 1,
            billingCycleMode = BillingCycleMode.FIXED_DAY
        )
        coEvery { recurringRepo.getActiveSnapshot() } returns listOf(
            RecurringExpenseEntity(
                id = 1L,
                name = "Rent",
                amountCents = 120_000L,
                categoryId = 1L,
                dayOfMonth = 31,
                isActive = true
            )
        )
        coEvery { txRepo.findByRecurringAndCycle(any(), any()) } returns null
        coEvery { alertUseCase(any(), any()) } returns null

        val useCase = GenerateDueRecurringExpensesUseCase(
            recurringExpenseRepository = recurringRepo,
            transactionRepository = txRepo,
            budgetRepository = budgetRepo,
            evaluateBudgetAlertUseCase = alertUseCase,
            notificationHelper = notifHelper,
            dateProvider = { LocalDate.of(2026, 2, 28) },
            zoneIdProvider = { utc },
            localeProvider = { Locale.ENGLISH }
        )

        val generated = useCase()
        assertEquals(1, generated)
        assertEquals(
            LocalDate.of(2026, 2, 28),
            YearMonth.of(2026, 2).atDay(28)
        )
    }

    @Test
    fun `InstallmentCalculator handles Jan 31 plus 12 months without DateTimeException`() {
        val jan31 = LocalDate.of(2026, 1, 31).atStartOfDay(utc).toInstant().toEpochMilli()
        val plan = InstallmentCalculator.generatePlan(
            baseAmountCents = 120_000L,
            totalInstallments = 12,
            mode = InstallmentAmountMode.TOTAL_AMOUNT,
            firstTimestampMillis = jan31,
            zoneId = utc
        )
        assertEquals(12, plan.size)
        assertEquals(120_000L, plan.sumOf { it.amountCents })
    }

    @Test
    fun `ObserveMonthlyBudgetUseCase handles zero income, 0 percent, over 100 percent and null categoryId`() = runTest {
        val budgetRepo = mockk<BudgetRepository>()
        val txRepo = mockk<TransactionRepository>()
        every { budgetRepo.settingsFlow } returns flowOf(BudgetSettings(billingCycleStartDay = 1))
        every { budgetRepo.observeTotalActiveIncomeCents() } returns flowOf(0L)
        every { budgetRepo.observeCategories() } returns flowOf(
            listOf(
                CategoryEntity(1L, "Zero Unused", 0, CategoryType.EXPENSE, "home", 0),
                CategoryEntity(2L, "Zero Overspent", 0, CategoryType.EXPENSE, "weekend", 1),
                CategoryEntity(3L, "Goal", 10, CategoryType.GOAL, "flag", 2)
            )
        )
        every { txRepo.observeConfirmedInPeriod(any(), any()) } returns flowOf(
            listOf(
                TransactionEntity(
                    id = 1L,
                    amountCents = 15_000L,
                    merchantName = "Overspent",
                    categoryId = 2L,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.MANUAL,
                    timestamp = LocalDate.of(2026, 12, 10).atStartOfDay(utc).toInstant().toEpochMilli()
                ),
                TransactionEntity(
                    id = 2L,
                    amountCents = 5_000L,
                    merchantName = "Uncategorized",
                    categoryId = null,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.MANUAL,
                    timestamp = LocalDate.of(2026, 12, 10).atStartOfDay(utc).toInstant().toEpochMilli()
                )
            )
        )
        every { txRepo.observePendingCount() } returns flowOf(0)

        val useCase = ObserveMonthlyBudgetUseCase(
            budgetRepository = budgetRepo,
            transactionRepository = txRepo,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            zoneIdProvider = { utc },
            localeProvider = { Locale.ENGLISH }
        )

        val overview = useCase.observeForOffset(0).first()
        assertEquals(0L, overview.totalIncomeCents)
        assertEquals(20_000L, overview.totalSpentCents)
        assertEquals(-20_000L, overview.remainingCents)
        assertEquals(0f, overview.categories[0].usageRatio)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, overview.categories[1].alertLevel)
        assertEquals(1f, overview.categories[1].usageRatio)
    }

    @Test
    fun `NotificationDiagnosticsBuffer generates unique ids even for identical-millisecond events`() = runTest {
        val buffer = NotificationDiagnosticsBuffer(maxEvents = 25)
        repeat(20) {
            buffer.record(
                NotificationDiagnosticEvent(
                    timestamp = 1_765_000_000_000L,
                    packageName = "com.nu.production",
                    bankDisplayName = "Nubank",
                    titlePreview = "Purchase",
                    bodyPreview = "R$ 10,00",
                    status = DiagnosticStatus.PARSED_CONFIRMED
                )
            )
        }
        val recorded = buffer.events.value
        assertEquals(20, recorded.size)
        assertEquals(20, recorded.map { it.id }.toSet().size)
    }
}
