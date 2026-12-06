package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.domain.util.CyclePaceCalculator
import com.meraki.financas.domain.util.CyclePaceInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveMonthlyBudgetUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    operator fun invoke(
        referenceDate: LocalDate = currentDateProvider?.today() ?: dateProvider()
    ): Flow<MonthlyBudgetOverview> {
        val todayFlow = currentDateProvider?.currentDate ?: flowOf(dateProvider())
        return combine(budgetRepository.settingsFlow, todayFlow) { settings, today ->
            settings to today
        }.flatMapLatest { (settings, today) ->
            val zoneId = zoneIdProvider()
            val period = BillingCycleCalculator.calculate(
                referenceDate = referenceDate,
                billingCycleStartDay = settings.billingCycleStartDay,
                zoneId = zoneId,
                mode = settings.billingCycleMode,
                businessDay = settings.billingCycleBusinessDay,
                locale = localeProvider()
            )
            val cyclePace = CyclePaceCalculator.calculate(
                period = period,
                today = today,
                zoneId = zoneId
            )
            observePeriodOverview(
                period = period,
                cyclePace = cyclePace,
                settings = settings
            )
        }
    }

    fun observeForOffset(monthOffset: Int): Flow<MonthlyBudgetOverview> {
        val todayFlow = currentDateProvider?.currentDate ?: flowOf(dateProvider())
        return combine(budgetRepository.settingsFlow, todayFlow) { settings, today ->
            settings to today
        }.flatMapLatest { (settings, today) ->
            val zoneId = zoneIdProvider()
            val period = BillingCycleCalculator.calculateForOffset(
                today = today,
                monthOffset = monthOffset,
                mode = settings.billingCycleMode,
                fixedDay = settings.billingCycleStartDay,
                businessDay = settings.billingCycleBusinessDay,
                zoneId = zoneId,
                locale = localeProvider()
            )
            val cyclePace = CyclePaceCalculator.calculate(
                period = period,
                today = today,
                zoneId = zoneId
            )
            observePeriodOverview(
                period = period,
                cyclePace = cyclePace,
                settings = settings
            )
        }
    }

    internal fun observePeriodOverview(
        period: BillingCyclePeriod,
        cyclePace: CyclePaceInfo,
        settings: BudgetSettings
    ): Flow<MonthlyBudgetOverview> =
        combine(
            budgetRepository.observeTotalActiveIncomeCents(),
            budgetRepository.observeCategories(),
            transactionRepository.observeConfirmedInPeriod(
                startMillis = period.startMillis,
                endMillis = period.endMillis
            ),
            transactionRepository.observePendingCount()
        ) { totalIncomeCents, categories, confirmedTransactions, pendingCount ->
            val spentByCategory = buildMap<Long, Long> {
                for (tx in confirmedTransactions) {
                    val categoryId = tx.categoryId ?: continue
                    put(categoryId, (get(categoryId) ?: 0L) + tx.amountCents)
                }
            }

            val categorySummaries = categories.map { category ->
                buildCategorySummary(
                    category = category,
                    totalIncomeCents = totalIncomeCents,
                    spentCents = spentByCategory[category.id] ?: 0L,
                    warningThresholdPercent = settings.warningThresholdPercent
                )
            }

            val totalSpentCents = confirmedTransactions.sumOf { it.amountCents }
            val remainingCents = totalIncomeCents - totalSpentCents
            val overallUsagePercent = if (totalIncomeCents > 0L) {
                (totalSpentCents.toDouble() * 100.0) / totalIncomeCents.toDouble()
            } else {
                0.0
            }
            val expenseCategories = categorySummaries.filter {
                it.category.type == CategoryType.EXPENSE
            }
            val suggestedDailyExpenseCents = if (cyclePace.isCurrentCycle && expenseCategories.isNotEmpty()) {
                CyclePaceCalculator.computeSuggestedDailyBudgetCents(
                    remainingExpenseCents = expenseCategories.sumOf { it.remainingCents },
                    daysRemaining = cyclePace.daysRemaining
                )
            } else {
                null
            }

            MonthlyBudgetOverview(
                period = period,
                totalIncomeCents = totalIncomeCents,
                totalSpentCents = totalSpentCents,
                remainingCents = remainingCents,
                overallUsagePercent = overallUsagePercent,
                categories = categorySummaries,
                pendingCount = pendingCount,
                cyclePace = cyclePace,
                suggestedDailyExpenseCents = suggestedDailyExpenseCents,
                currency = settings.currency
            )
        }

    private fun buildCategorySummary(
        category: CategoryEntity,
        totalIncomeCents: Long,
        spentCents: Long,
        warningThresholdPercent: Int
    ): CategoryBudgetSummary {
        val allocatedCents = calculateAllocatedCents(
            totalIncomeCents = totalIncomeCents,
            percentage = category.percentage
        )
        val remainingCents = allocatedCents - spentCents
        val usageRatio = when {
            allocatedCents > 0L -> spentCents.toFloat() / allocatedCents.toFloat()
            spentCents > 0L -> 1f
            else -> 0f
        }
        val usagePercent = when {
            allocatedCents > 0L -> (spentCents.toDouble() * 100.0) / allocatedCents.toDouble()
            spentCents > 0L -> 100.0
            else -> 0.0
        }
        val alertLevel = evaluateAlertLevel(
            type = category.type,
            allocatedCents = allocatedCents,
            spentCents = spentCents,
            warningThresholdPercent = warningThresholdPercent
        )

        return CategoryBudgetSummary(
            category = category,
            allocatedCents = allocatedCents,
            spentCents = spentCents,
            remainingCents = remainingCents,
            usageRatio = usageRatio,
            usagePercent = usagePercent,
            alertLevel = alertLevel
        )
    }

    companion object {
        /**
         * Calcula o teto/meta alocado em centavos usando arredondamento half-up exato em Long.
         */
        fun calculateAllocatedCents(totalIncomeCents: Long, percentage: Int): Long {
            if (totalIncomeCents <= 0L || percentage <= 0) return 0L
            return ((totalIncomeCents * percentage) + 50L) / 100L
        }

        fun evaluateAlertLevel(
            type: CategoryType,
            allocatedCents: Long,
            spentCents: Long,
            warningThresholdPercent: Int
        ): BudgetAlertLevel {
            return when (type) {
                CategoryType.EXPENSE -> when {
                    allocatedCents <= 0L ->
                        if (spentCents > 0L) BudgetAlertLevel.EXCEEDED_100 else BudgetAlertLevel.NORMAL
                    spentCents >= allocatedCents -> BudgetAlertLevel.EXCEEDED_100
                    (spentCents.toDouble() * 100.0) / allocatedCents.toDouble() >=
                        warningThresholdPercent.toDouble() -> BudgetAlertLevel.WARNING_80
                    else -> BudgetAlertLevel.NORMAL
                }

                CategoryType.GOAL -> {
                    if (allocatedCents > 0L && spentCents >= allocatedCents) {
                        BudgetAlertLevel.GOAL_REACHED
                    } else {
                        BudgetAlertLevel.NORMAL
                    }
                }
            }
        }
    }
}
