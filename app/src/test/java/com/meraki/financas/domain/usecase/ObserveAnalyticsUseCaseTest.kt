package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class ObserveAnalyticsUseCaseTest {

    private val budgetRepository: BudgetRepository = mockk()
    private val transactionRepository: TransactionRepository = mockk()

    private val categories = listOf(
        CategoryEntity(1L, "Custos Fixos", 9, CategoryType.EXPENSE, "home", 0),
        CategoryEntity(2L, "Conforto", 9, CategoryType.EXPENSE, "weekend", 1),
        CategoryEntity(3L, "Metas", 32, CategoryType.GOAL, "flag", 2),
        CategoryEntity(4L, "Liberdade Financeira", 50, CategoryType.GOAL, "trending_up", 3)
    )

    private val categoriesWithSubs = listOf(
        CategoryWithSubcategories(
            category = categories[0],
            subcategories = listOf(
                SubcategoryEntity(11L, 1L, "Transporte", 0),
                SubcategoryEntity(12L, 1L, "Mantimentos Básicos", 1)
            )
        ),
        CategoryWithSubcategories(
            category = categories[1],
            subcategories = listOf(
                SubcategoryEntity(21L, 2L, "Restaurantes / Lazer", 0)
            )
        ),
        CategoryWithSubcategories(category = categories[2], subcategories = emptyList()),
        CategoryWithSubcategories(category = categories[3], subcategories = emptyList())
    )

    private fun createUseCase(
        locale: Locale = Locale.forLanguageTag("pt-BR")
    ): ObserveAnalyticsUseCase {
        val observeMonthlyBudgetUseCase = ObserveMonthlyBudgetUseCase(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            zoneIdProvider = { ZoneOffset.UTC },
            localeProvider = { locale }
        )
        return ObserveAnalyticsUseCase(
            observeMonthlyBudgetUseCase = observeMonthlyBudgetUseCase,
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            zoneIdProvider = { ZoneOffset.UTC },
            localeProvider = { locale }
        )
    }

    private fun utcMillis(year: Int, month: Int, day: Int): Long =
        LocalDateTime.of(year, month, day, 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun `calcula historico de 6 meses e rankings de subcategorias e estabelecimentos`() = runTest {
        val julyTx = confirmedTx(1L, 10_000L, "Mercado Julho", 1L, 12L, utcMillis(2026, 7, 10))
        val novTx = confirmedTx(2L, 25_000L, "Viagem Novembro", 2L, 21L, utcMillis(2026, 11, 15))
        val decTxs = listOf(
            confirmedTx(3L, 12_000L, "Padaria São João", 1L, 12L, utcMillis(2026, 12, 2)),
            confirmedTx(4L, 8_000L, "PADARIA SAO JOAO", 1L, 12L, utcMillis(2026, 12, 5)),
            confirmedTx(5L, 10_000L, "iFood", 2L, 21L, utcMillis(2026, 12, 6)),
            confirmedTx(6L, 5_000L, "Uber", 1L, 11L, utcMillis(2026, 12, 8))
        )

        every { budgetRepository.settingsFlow } returns flowOf(BudgetSettings(billingCycleStartDay = 1))
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(200_500L)
        every { budgetRepository.observeCategories() } returns flowOf(categories)
        every { budgetRepository.observeCategoriesWithSubcategories() } returns flowOf(categoriesWithSubs)
        every { transactionRepository.observePendingCount() } returns flowOf(0)

        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } answers {
            val start = firstArg<Long>()
            val end = secondArg<Long>()
            val all = listOf(julyTx, novTx) + decTxs
            flowOf(all.filter { it.timestamp >= start && it.timestamp < end })
        }
        every { transactionRepository.observeConfirmedInstallmentsInRange(any(), any()) } returns flowOf(emptyList())

        val analytics = createUseCase().invoke(LocalDate.of(2026, 12, 15)).first()

        assertEquals(6, analytics.monthlyHistory.size)
        assertEquals(listOf("Jul", "Ago", "Set", "Out", "Nov", "Dez"), analytics.monthlyHistory.map { it.shortLabel })
        assertEquals(10_000L, analytics.monthlyHistory[0].spentCents)
        assertEquals(0L, analytics.monthlyHistory[1].spentCents)
        assertEquals(25_000L, analytics.monthlyHistory[4].spentCents)
        assertEquals(35_000L, analytics.monthlyHistory[5].spentCents)
        assertTrue(analytics.monthlyHistory[5].isSelected)
        assertFalse(analytics.monthlyHistory[4].isSelected)

        // Top subcategorias do ciclo atual (total = 35_000L)
        assertEquals(3, analytics.topSubcategories.size)
        assertEquals("Mantimentos Básicos", analytics.topSubcategories[0].subcategoryName)
        assertEquals(20_000L, analytics.topSubcategories[0].spentCents)
        assertEquals("Restaurantes / Lazer", analytics.topSubcategories[1].subcategoryName)
        assertEquals(10_000L, analytics.topSubcategories[1].spentCents)
        assertEquals("Transporte", analytics.topSubcategories[2].subcategoryName)
        assertEquals(5_000L, analytics.topSubcategories[2].spentCents)

        // Top estabelecimentos agrupados por nome normalizado
        assertEquals(3, analytics.topMerchants.size)
        assertEquals(20_000L, analytics.topMerchants[0].spentCents)
        assertEquals(2, analytics.topMerchants[0].transactionCount)
        assertEquals(10_000L, analytics.topMerchants[1].spentCents)
        assertEquals(5_000L, analytics.topMerchants[2].spentCents)
    }

    @Test
    fun `comporta-se com seguranca em mes sem transacoes e renda zero`() = runTest {
        every { budgetRepository.settingsFlow } returns flowOf(BudgetSettings(billingCycleStartDay = 1))
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(0L)
        every { budgetRepository.observeCategories() } returns flowOf(categories)
        every { budgetRepository.observeCategoriesWithSubcategories() } returns flowOf(categoriesWithSubs)
        every { transactionRepository.observePendingCount() } returns flowOf(0)
        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } returns flowOf(emptyList())
        every { transactionRepository.observeConfirmedInstallmentsInRange(any(), any()) } returns flowOf(emptyList())

        val analytics = createUseCase().invoke(LocalDate.of(2026, 12, 15)).first()

        assertEquals(6, analytics.monthlyHistory.size)
        assertTrue(analytics.monthlyHistory.all { it.spentCents == 0L })
        assertTrue(analytics.topSubcategories.isEmpty())
        assertTrue(analytics.topMerchants.isEmpty())
        assertTrue(analytics.futureInstallments.isEmpty())
        assertEquals(0.0, analytics.monthlyOverview.overallUsagePercent, 0.0001)
    }

    @Test
    fun `analytics formats short month labels and cycle label in English when locale is EN`() = runTest {
        every { budgetRepository.settingsFlow } returns flowOf(BudgetSettings(billingCycleStartDay = 1))
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(0L)
        every { budgetRepository.observeCategories() } returns flowOf(categories)
        every { budgetRepository.observeCategoriesWithSubcategories() } returns flowOf(categoriesWithSubs)
        every { transactionRepository.observePendingCount() } returns flowOf(0)
        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } returns flowOf(emptyList())
        every { transactionRepository.observeConfirmedInstallmentsInRange(any(), any()) } returns flowOf(emptyList())

        val useCase = createUseCase(locale = Locale.ENGLISH)
        val analytics = useCase.invoke(LocalDate.of(2026, 12, 15)).first()

        assertEquals(
            listOf("Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
            analytics.monthlyHistory.map { it.shortLabel }
        )
        assertEquals("December 2026", analytics.monthlyOverview.period.label)
    }

    @Test
    fun `projeta compromissos futuros de parcelas apenas nos ciclos com saldo positivo`() = runTest {
        val janInstallment1 = confirmedTx(10L, 10_000L, "Notebook", 1L, 12L, utcMillis(2027, 1, 15)).copy(
            installmentGroupId = "g1",
            installmentNumber = 2,
            installmentTotal = 4
        )
        val janInstallment2 = confirmedTx(11L, 5_000L, "Curso", 1L, 12L, utcMillis(2027, 1, 20)).copy(
            installmentGroupId = "g2",
            installmentNumber = 2,
            installmentTotal = 2
        )
        val marInstallment = confirmedTx(12L, 10_000L, "Notebook", 1L, 12L, utcMillis(2027, 3, 15)).copy(
            installmentGroupId = "g1",
            installmentNumber = 4,
            installmentTotal = 4
        )

        every { budgetRepository.settingsFlow } returns flowOf(BudgetSettings(billingCycleStartDay = 1))
        every { budgetRepository.observeTotalActiveIncomeCents() } returns flowOf(200_000L)
        every { budgetRepository.observeCategories() } returns flowOf(categories)
        every { budgetRepository.observeCategoriesWithSubcategories() } returns flowOf(categoriesWithSubs)
        every { transactionRepository.observePendingCount() } returns flowOf(0)
        every { transactionRepository.observeConfirmedInPeriod(any(), any()) } returns flowOf(emptyList())
        every { transactionRepository.observeConfirmedInstallmentsInRange(any(), any()) } returns flowOf(
            listOf(janInstallment1, janInstallment2, marInstallment)
        )

        val analytics = createUseCase().invoke(LocalDate.of(2026, 12, 15)).first()

        assertEquals(2, analytics.futureInstallments.size)
        assertEquals("2027-01", analytics.futureInstallments[0].period.cycleKey)
        assertEquals(2, analytics.futureInstallments[0].installmentsCount)
        assertEquals(15_000L, analytics.futureInstallments[0].totalCents)

        assertEquals("2027-03", analytics.futureInstallments[1].period.cycleKey)
        assertEquals(1, analytics.futureInstallments[1].installmentsCount)
        assertEquals(10_000L, analytics.futureInstallments[1].totalCents)
    }

    private fun confirmedTx(
        id: Long,
        amountCents: Long,
        merchant: String,
        categoryId: Long,
        subcategoryId: Long,
        timestamp: Long
    ) = TransactionEntity(
        id = id,
        amountCents = amountCents,
        merchantName = merchant,
        categoryId = categoryId,
        subcategoryId = subcategoryId,
        status = TransactionStatus.CONFIRMED,
        origin = TransactionOrigin.MANUAL,
        timestamp = timestamp
    )
}
