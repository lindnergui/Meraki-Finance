package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.RecurringExpenseRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.service.MerakiNotificationHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class GenerateDueRecurringExpensesUseCaseTest {

    private val recurringExpenseRepository: RecurringExpenseRepository = mockk()
    private val transactionRepository: TransactionRepository = mockk()
    private val budgetRepository: BudgetRepository = mockk()
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase = mockk()
    private val notificationHelper: MerakiNotificationHelper = mockk(relaxed = true)

    private fun createUseCase(referenceDate: LocalDate) = GenerateDueRecurringExpensesUseCase(
        recurringExpenseRepository = recurringExpenseRepository,
        transactionRepository = transactionRepository,
        budgetRepository = budgetRepository,
        evaluateBudgetAlertUseCase = evaluateBudgetAlertUseCase,
        notificationHelper = notificationHelper,
        dateProvider = { referenceDate },
        zoneIdProvider = { ZoneOffset.UTC },
        runInTransaction = { block -> block() }
    )

    @Test
    fun `nao gera despesas quando onboarding ainda nao foi concluido`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(onboardingCompleted = false)

        val generated = createUseCase(LocalDate.of(2026, 12, 10)).invoke()

        assertEquals(0, generated)
        coVerify(exactly = 0) { recurringExpenseRepository.getActiveSnapshot() }
    }

    @Test
    fun `gera despesa fixa apenas quando dia do vencimento no ciclo ja chegou`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(
            onboardingCompleted = true,
            billingCycleStartDay = 1
        )
        val dueExpense = RecurringExpenseEntity(
            id = 10L,
            name = "Internet Fibra",
            amountCents = 129_90L,
            categoryId = 1L,
            subcategoryId = 2L,
            dayOfMonth = 5
        )
        val futureExpense = RecurringExpenseEntity(
            id = 11L,
            name = "Aluguel",
            amountCents = 2500_00L,
            categoryId = 1L,
            subcategoryId = null,
            dayOfMonth = 15
        )
        coEvery { recurringExpenseRepository.getActiveSnapshot() } returns listOf(dueExpense, futureExpense)
        coEvery { transactionRepository.findByRecurringAndCycle(10L, "2026-12") } returns null
        coEvery { transactionRepository.insertAll(any()) } returns Unit
        coEvery { evaluateBudgetAlertUseCase(1L, LocalDate.of(2026, 12, 10)) } returns null

        val generated = createUseCase(LocalDate.of(2026, 12, 10)).invoke()

        assertEquals(1, generated)
        coVerify(exactly = 1) {
            transactionRepository.insertAll(
                match { list ->
                    list.size == 1 &&
                        list.first().merchantName == "Internet Fibra" &&
                        list.first().amountCents == 129_90L &&
                        list.first().recurringExpenseId == 10L &&
                        list.first().recurringCycleKey == "2026-12" &&
                        list.first().status == TransactionStatus.CONFIRMED &&
                        Instant.ofEpochMilli(list.first().timestamp).atZone(ZoneOffset.UTC).toLocalDate() == LocalDate.of(2026, 12, 5)
                }
            )
        }
    }

    @Test
    fun `idempotente mesmo quando lancamento existente no ciclo foi descartado ou ja confirmado`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(
            onboardingCompleted = true,
            billingCycleStartDay = 1
        )
        val expense = RecurringExpenseEntity(
            id = 20L,
            name = "Streaming",
            amountCents = 44_90L,
            categoryId = 2L,
            dayOfMonth = 5
        )
        coEvery { recurringExpenseRepository.getActiveSnapshot() } returns listOf(expense)
        coEvery { transactionRepository.findByRecurringAndCycle(20L, "2026-12") } returns TransactionEntity(
            id = 999L,
            amountCents = 44_90L,
            merchantName = "Streaming",
            categoryId = 2L,
            status = TransactionStatus.DISMISSED,
            origin = TransactionOrigin.MANUAL,
            timestamp = 1_796_500_000_000L,
            recurringExpenseId = 20L,
            recurringCycleKey = "2026-12"
        )

        val generated = createUseCase(LocalDate.of(2026, 12, 10)).invoke()

        assertEquals(0, generated)
        coVerify(exactly = 0) { transactionRepository.insertAll(any()) }
    }

    @Test
    fun `ajusta dia 31 para 28 em fevereiro e respeita ciclo customizado`() = runTest {
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings(
            onboardingCompleted = true,
            billingCycleStartDay = 1
        )
        val monthEndExpense = RecurringExpenseEntity(
            id = 30L,
            name = "Condomínio",
            amountCents = 650_00L,
            categoryId = 1L,
            dayOfMonth = 31
        )
        coEvery { recurringExpenseRepository.getActiveSnapshot() } returns listOf(monthEndExpense)
        coEvery { transactionRepository.findByRecurringAndCycle(30L, "2025-02") } returns null
        coEvery { transactionRepository.insertAll(any()) } returns Unit
        coEvery { evaluateBudgetAlertUseCase(1L, LocalDate.of(2025, 2, 28)) } returns null

        val febGenerated = createUseCase(LocalDate.of(2025, 2, 28)).invoke()

        assertEquals(1, febGenerated)
        coVerify {
            transactionRepository.insertAll(
                match { list ->
                    Instant.ofEpochMilli(list.first().timestamp).atZone(ZoneOffset.UTC).toLocalDate() == LocalDate.of(2025, 2, 28)
                }
            )
        }
    }
}
