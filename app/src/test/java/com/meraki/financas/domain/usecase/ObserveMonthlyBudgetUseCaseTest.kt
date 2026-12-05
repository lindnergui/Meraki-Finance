package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ObserveMonthlyBudgetUseCaseTest {

    private val budgetRepository: BudgetRepository = mockk()
    private val transactionRepository: TransactionRepository = mockk()

    private val seedCategories = listOf(
        CategoryEntity(id = 1L, name = "Custos Fixos", percentage = 9, type = CategoryType.EXPENSE, iconKey = "home", displayOrder = 0),
        CategoryEntity(id = 2L, name = "Conforto", percentage = 9, type = CategoryType.EXPENSE, iconKey = "weekend", displayOrder = 1),
        CategoryEntity(id = 3L, name = "Metas", percentage = 32, type = CategoryType.GOAL, iconKey = "flag", displayOrder = 2),
        CategoryEntity(id = 4L, name = "Liberdade Financeira", percentage = 50, type = CategoryType.GOAL, iconKey = "trending_up", displayOrder = 3)
    )

    private fun createUseCase(): ObserveMonthlyBudgetUseCase =
        ObserveMonthlyBudgetUseCase(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            zoneIdProvider = { ZoneOffset.UTC }
        )

    @Test
    fun `calcula alocacao exata em centavos para renda 200500L e classifica alertas corretamente`() = runTest {
        every { budgetRepository.settingsFlow } returns flowOf(
            BudgetSettings(
                onboardingCompleted = true,
                billingCycleStartDay = 1,
                alertsEnabled = true,
                warningThresholdPercent = 80
            )
        )
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(200_500L)
        every { budgetRepository.observeCategories() } returns flowOf(seedCategories)
        every { transactionRepository.observePendingCount() } returns flowOf(2)
        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } returns flowOf(
            listOf(
                // Custos Fixos: 14436 / 18045 = 80.0% -> WARNING_80
                confirmedTx(id = 1L, categoryId = 1L, amountCents = 14_436L),
                // Conforto: 18500 / 18045 >= 100% -> EXCEEDED_100
                confirmedTx(id = 2L, categoryId = 2L, amountCents = 18_500L),
                // Metas (GOAL): 64160 / 64160 = 100% -> GOAL_REACHED
                confirmedTx(id = 3L, categoryId = 3L, amountCents = 64_160L),
                // Liberdade Financeira (GOAL): 110000 / 100250 >= 100% -> GOAL_REACHED (nunca EXCEEDED_100)
                confirmedTx(id = 4L, categoryId = 4L, amountCents = 110_000L)
            )
        )

        val overview = createUseCase().invoke().first()

        assertEquals("2026-12", overview.period.cycleKey)
        assertEquals(200_500L, overview.totalIncomeCents)
        assertEquals(207_096L, overview.totalSpentCents)
        assertEquals(-6_596L, overview.remainingCents)
        assertEquals(2, overview.pendingCount)
        assertEquals(4, overview.categories.size)

        val fixed = overview.categories[0]
        assertEquals(18_045L, fixed.allocatedCents)
        assertEquals(14_436L, fixed.spentCents)
        assertEquals(3_609L, fixed.remainingCents)
        assertEquals(BudgetAlertLevel.WARNING_80, fixed.alertLevel)

        val comfort = overview.categories[1]
        assertEquals(18_045L, comfort.allocatedCents)
        assertEquals(18_500L, comfort.spentCents)
        assertEquals(-455L, comfort.remainingCents)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, comfort.alertLevel)

        val goals = overview.categories[2]
        assertEquals(64_160L, goals.allocatedCents)
        assertEquals(64_160L, goals.spentCents)
        assertEquals(BudgetAlertLevel.GOAL_REACHED, goals.alertLevel)

        val freedom = overview.categories[3]
        assertEquals(100_250L, freedom.allocatedCents)
        assertEquals(110_000L, freedom.spentCents)
        assertEquals(BudgetAlertLevel.GOAL_REACHED, freedom.alertLevel)
    }

    @Test
    fun `categoria EXPENSE abaixo de 80 por cento permanece NORMAL`() = runTest {
        every { budgetRepository.settingsFlow } returns flowOf(BudgetSettings(warningThresholdPercent = 80))
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(200_500L)
        every { budgetRepository.observeCategories() } returns flowOf(seedCategories)
        every { transactionRepository.observePendingCount() } returns flowOf(0)
        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } returns flowOf(
            listOf(
                confirmedTx(id = 1L, categoryId = 1L, amountCents = 14_435L), // 79,99%
                confirmedTx(id = 2L, categoryId = 3L, amountCents = 30_000L)  // GOAL < 100%
            )
        )

        val overview = createUseCase().invoke().first()

        assertEquals(BudgetAlertLevel.NORMAL, overview.categories[0].alertLevel)
        assertEquals(BudgetAlertLevel.NORMAL, overview.categories[2].alertLevel)
    }

    private fun confirmedTx(id: Long, categoryId: Long, amountCents: Long) = TransactionEntity(
        id = id,
        amountCents = amountCents,
        merchantName = "Teste $id",
        categoryId = categoryId,
        status = TransactionStatus.CONFIRMED,
        origin = TransactionOrigin.MANUAL,
        timestamp = 1_797_000_000_000L
    )
}
