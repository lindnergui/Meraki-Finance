package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.RecurringExpenseRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.service.MerakiNotificationHelper
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/**
 * Gera automaticamente os lançamentos de despesas fixas recorrentes cuja data de
 * vencimento no ciclo financeiro atual já foi atingida, de forma estritamente idempotente
 * por par `(recurringExpenseId, cycleKey)`.
 */
class GenerateDueRecurringExpensesUseCase(
    private val recurringExpenseRepository: RecurringExpenseRepository,
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val currentDateProvider: CurrentDateProvider? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    private val mutex = Mutex()

    suspend operator fun invoke(
        referenceDate: LocalDate = currentDateProvider?.today() ?: dateProvider()
    ): Int = mutex.withLock {
        val settings = budgetRepository.getSettingsSnapshot()
        if (!settings.onboardingCompleted) return@withLock 0

        val activeExpenses = recurringExpenseRepository.getActiveSnapshot()
        if (activeExpenses.isEmpty()) return@withLock 0

        val zoneId = zoneIdProvider()
        val locale = localeProvider()
        val period = BillingCycleCalculator.calculate(
            referenceDate = referenceDate,
            billingCycleStartDay = settings.billingCycleStartDay,
            zoneId = zoneId,
            mode = settings.billingCycleMode,
            businessDay = settings.billingCycleBusinessDay,
            locale = locale
        )
        val defaultRecurringNote = if (AppLanguage.isPortuguese(locale)) {
            DEFAULT_RECURRING_NOTE_PT_BR
        } else {
            DEFAULT_RECURRING_NOTE_EN
        }

        val generatedEntities = mutableListOf<TransactionEntity>()
        val affectedCategoryIds = linkedSetOf<Long>()

        databaseLoop@ runInTransaction {
            for (expense in activeExpenses) {
                val dueDate = resolveDueDateInPeriod(expense.dayOfMonth, period, zoneId) ?: continue
                if (dueDate.isAfter(referenceDate)) continue

                val existing = transactionRepository.findByRecurringAndCycle(
                    recurringExpenseId = expense.id,
                    recurringCycleKey = period.cycleKey
                )
                if (existing != null) continue

                val dueTimestamp = dueDate
                    .atTime(DEFAULT_GENERATION_HOUR, 0)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()

                generatedEntities += TransactionEntity(
                    amountCents = expense.amountCents,
                    merchantName = expense.name,
                    categoryId = expense.categoryId,
                    subcategoryId = expense.subcategoryId,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.MANUAL,
                    timestamp = dueTimestamp,
                    notes = expense.notes ?: defaultRecurringNote,
                    recurringExpenseId = expense.id,
                    recurringCycleKey = period.cycleKey
                )
                affectedCategoryIds += expense.categoryId
            }

            if (generatedEntities.isNotEmpty()) {
                transactionRepository.insertAll(generatedEntities)
            }
        }

        for (categoryId in affectedCategoryIds) {
            val alertEvent = evaluateBudgetAlertUseCase(
                categoryId = categoryId,
                referenceDate = referenceDate
            )
            if (alertEvent != null) {
                notificationHelper.notifyBudgetAlert(alertEvent)
            }
        }

        generatedEntities.size
    }

    internal fun resolveDueDateInPeriod(
        dayOfMonth: Int,
        period: BillingCyclePeriod,
        zoneId: ZoneId = zoneIdProvider()
    ): LocalDate? {
        val periodStartDate = Instant.ofEpochMilli(period.startMillis)
            .atZone(zoneId)
            .toLocalDate()
        val periodEndExclusiveDate = Instant.ofEpochMilli(period.endMillis)
            .atZone(zoneId)
            .toLocalDate()
        val safeDay = dayOfMonth.coerceIn(1, 31)

        val firstMonth = YearMonth.from(periodStartDate)
        val firstCandidate = firstMonth.atDay(minOf(safeDay, firstMonth.lengthOfMonth()))
        if (!firstCandidate.isBefore(periodStartDate) && firstCandidate.isBefore(periodEndExclusiveDate)) {
            return firstCandidate
        }

        val secondMonth = firstMonth.plusMonths(1)
        val secondCandidate = secondMonth.atDay(minOf(safeDay, secondMonth.lengthOfMonth()))
        if (!secondCandidate.isBefore(periodStartDate) && secondCandidate.isBefore(periodEndExclusiveDate)) {
            return secondCandidate
        }

        return null
    }

    companion object {
        private const val DEFAULT_GENERATION_HOUR = 9
        private const val DEFAULT_RECURRING_NOTE_PT_BR = "Despesa fixa recorrente"
        private const val DEFAULT_RECURRING_NOTE_EN = "Recurring fixed expense"
    }
}
