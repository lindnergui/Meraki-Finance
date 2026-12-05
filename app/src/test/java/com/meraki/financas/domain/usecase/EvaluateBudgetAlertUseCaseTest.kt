package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class EvaluateBudgetAlertUseCaseTest {

    private val budgetRepository: BudgetRepository = mockk()
    private val transactionRepository: TransactionRepository = mockk()
    private val keywordRuleRepository: KeywordRuleRepository = mockk()

    private val expenseCategory = CategoryEntity(
        id = 1L,
        name = "Custos Fixos",
        percentage = 10,
        type = CategoryType.EXPENSE,
        iconKey = "home",
        displayOrder = 0
    )

    private val goalCategory = CategoryEntity(
        id = 4L,
        name = "Liberdade Financeira",
        percentage = 50,
        type = CategoryType.GOAL,
        iconKey = "trending_up",
        displayOrder = 3
    )

    private fun createUseCase(): EvaluateBudgetAlertUseCase =
        EvaluateBudgetAlertUseCase(
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
            keywordRuleRepository = keywordRuleRepository,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            zoneIdProvider = { ZoneOffset.UTC }
        )

    @Test
    fun `emite alerta WARNING_80 apenas uma vez por ciclo e categoria`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(alertsEnabled = true, warningThresholdPercent = 80)
        coEvery { budgetRepository.getCategoryById(1L) } returns expenseCategory
        coEvery { budgetRepository.getTotalActiveIncomeCents() } returns 100_000L // limite = 10.000
        coEvery { transactionRepository.getConfirmedSpentForCategoryInPeriod(1L, any(), any()) } returns 8_500L

        coEvery { keywordRuleRepository.hasAlertBeenLogged("2026-12", 1L, BudgetAlertLevel.WARNING_80) } returnsMany listOf(false, true)
        coEvery { keywordRuleRepository.recordAlertLogged("2026-12", 1L, BudgetAlertLevel.WARNING_80, any()) } returns true

        val useCase = createUseCase()
        val firstEvent = useCase(categoryId = 1L)
        val secondEvent = useCase(categoryId = 1L)

        assertNotNull(firstEvent)
        assertEquals(BudgetAlertLevel.WARNING_80, firstEvent!!.alertLevel)
        assertEquals("2026-12", firstEvent.cycleKey)
        assertEquals(8_500L, firstEvent.spentCents)
        assertEquals(10_000L, firstEvent.allocatedCents)
        assertNull(secondEvent)
        coVerify(exactly = 1) {
            keywordRuleRepository.recordAlertLogged("2026-12", 1L, BudgetAlertLevel.WARNING_80, any())
        }
    }

    @Test
    fun `emite alerta EXCEEDED_100 mesmo quando WARNING_80 ja foi registrado no ciclo`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(alertsEnabled = true, warningThresholdPercent = 80)
        coEvery { budgetRepository.getCategoryById(1L) } returns expenseCategory
        coEvery { budgetRepository.getTotalActiveIncomeCents() } returns 100_000L
        coEvery { transactionRepository.getConfirmedSpentForCategoryInPeriod(1L, any(), any()) } returns 11_000L
        coEvery { keywordRuleRepository.hasAlertBeenLogged("2026-12", 1L, BudgetAlertLevel.EXCEEDED_100) } returns false
        coEvery { keywordRuleRepository.recordAlertLogged("2026-12", 1L, BudgetAlertLevel.EXCEEDED_100, any()) } returns true

        val event = createUseCase().invoke(categoryId = 1L)

        assertNotNull(event)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, event!!.alertLevel)
        coVerify(exactly = 1) {
            keywordRuleRepository.recordAlertLogged("2026-12", 1L, BudgetAlertLevel.EXCEEDED_100, any())
        }
    }

    @Test
    fun `nunca emite alerta para categoria GOAL`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(alertsEnabled = true)
        coEvery { budgetRepository.getCategoryById(4L) } returns goalCategory

        val event = createUseCase().invoke(categoryId = 4L)

        assertNull(event)
        coVerify(exactly = 0) { keywordRuleRepository.recordAlertLogged(any(), any(), any(), any()) }
    }

    @Test
    fun `nao emite alerta quando alertas estao desativados`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(alertsEnabled = false)

        val event = createUseCase().invoke(categoryId = 1L)

        assertNull(event)
        coVerify(exactly = 0) { budgetRepository.getCategoryById(any()) }
    }
}
