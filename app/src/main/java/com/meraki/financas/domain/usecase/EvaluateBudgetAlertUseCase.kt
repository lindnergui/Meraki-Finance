package com.meraki.financas.domain.usecase

import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrentDateProvider
import java.time.LocalDate
import java.time.ZoneId

/**
 * Avalia se uma categoria [CategoryType.EXPENSE] atingiu um novo nível de alerta no ciclo atual
 * e registra no log para evitar notificações duplicadas dentro do mesmo ciclo.
 */
class EvaluateBudgetAlertUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider? = null
) {
    suspend operator fun invoke(
        categoryId: Long,
        referenceDate: LocalDate = currentDateProvider?.today() ?: dateProvider()
    ): BudgetAlertEvent? {
        val settings = budgetRepository.getSettingsSnapshot()
        if (!settings.alertsEnabled) return null

        val category = budgetRepository.getCategoryById(categoryId) ?: return null
        if (category.type != CategoryType.EXPENSE) return null

        val totalIncomeCents = budgetRepository.getTotalActiveIncomeCents()
        val period = BillingCycleCalculator.calculate(
            referenceDate = referenceDate,
            billingCycleStartDay = settings.billingCycleStartDay,
            zoneId = zoneIdProvider(),
            mode = settings.billingCycleMode,
            businessDay = settings.billingCycleBusinessDay
        )
        val spentCents = transactionRepository.getConfirmedSpentForCategoryInPeriod(
            categoryId = categoryId,
            startMillis = period.startMillis,
            endMillis = period.endMillis
        )
        val allocatedCents = ObserveMonthlyBudgetUseCase.calculateAllocatedCents(
            totalIncomeCents = totalIncomeCents,
            percentage = category.percentage
        )

        val alertLevel = ObserveMonthlyBudgetUseCase.evaluateAlertLevel(
            type = category.type,
            allocatedCents = allocatedCents,
            spentCents = spentCents,
            warningThresholdPercent = settings.warningThresholdPercent
        )

        if (alertLevel != BudgetAlertLevel.WARNING_80 &&
            alertLevel != BudgetAlertLevel.EXCEEDED_100
        ) {
            return null
        }

        val alreadyLogged = keywordRuleRepository.hasAlertBeenLogged(
            cycleKey = period.cycleKey,
            categoryId = categoryId,
            alertLevel = alertLevel
        )
        if (alreadyLogged) return null

        val insertedNow = keywordRuleRepository.recordAlertLogged(
            cycleKey = period.cycleKey,
            categoryId = categoryId,
            alertLevel = alertLevel
        )
        if (!insertedNow) return null

        val usagePercent = if (allocatedCents > 0L) {
            (spentCents.toDouble() * 100.0) / allocatedCents.toDouble()
        } else {
            100.0
        }

        return BudgetAlertEvent(
            cycleKey = period.cycleKey,
            categoryId = categoryId,
            categoryName = category.name,
            alertLevel = alertLevel,
            spentCents = spentCents,
            allocatedCents = allocatedCents,
            usagePercent = usagePercent,
            currency = settings.currency
        )
    }
}
