package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AnalyticsOverview
import com.meraki.financas.domain.model.MerchantSpendItem
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.MonthlyHistoryPoint
import com.meraki.financas.domain.model.SubcategorySpendItem
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveAnalyticsUseCase(
    private val observeMonthlyBudgetUseCase: ObserveMonthlyBudgetUseCase,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    operator fun invoke(
        referenceDate: LocalDate = dateProvider()
    ): Flow<AnalyticsOverview> {
        return budgetRepository.settingsFlow.flatMapLatest { settings ->
            val zoneId = zoneIdProvider()
            val historyPeriods = (HISTORY_MONTHS_COUNT - 1 downTo 0).map { monthsBack ->
                BillingCycleCalculator.calculate(
                    referenceDate = referenceDate.minusMonths(monthsBack.toLong()),
                    billingCycleStartDay = settings.billingCycleStartDay,
                    zoneId = zoneId
                )
            }
            val oldestStartMillis = historyPeriods.first().startMillis
            val latestEndMillis = historyPeriods.last().endMillis

            combine(
                observeMonthlyBudgetUseCase(referenceDate),
                budgetRepository.observeCategoriesWithSubcategories(),
                transactionRepository.observeConfirmedInPeriod(
                    startMillis = oldestStartMillis,
                    endMillis = latestEndMillis
                )
            ) { monthlyOverview, categoriesWithSubs, historyTransactions ->
                buildAnalyticsOverview(
                    monthlyOverview = monthlyOverview,
                    historyPeriods = historyPeriods,
                    categoriesWithSubs = categoriesWithSubs,
                    historyTransactions = historyTransactions
                )
            }
        }
    }

    private fun buildAnalyticsOverview(
        monthlyOverview: MonthlyBudgetOverview,
        historyPeriods: List<BillingCyclePeriod>,
        categoriesWithSubs: List<CategoryWithSubcategories>,
        historyTransactions: List<TransactionEntity>
    ): AnalyticsOverview {
        val currentPeriod = monthlyOverview.period
        val currentTransactions = historyTransactions.filter { tx ->
            tx.timestamp >= currentPeriod.startMillis && tx.timestamp < currentPeriod.endMillis
        }

        val monthlyHistory = historyPeriods.map { period ->
            val periodSpent = historyTransactions
                .filter { tx -> tx.timestamp >= period.startMillis && tx.timestamp < period.endMillis }
                .sumOf { it.amountCents }
            MonthlyHistoryPoint(
                period = period,
                shortLabel = shortMonthLabel(period.cycleKey),
                spentCents = periodSpent,
                budgetedCents = monthlyOverview.totalIncomeCents,
                isSelected = period.cycleKey == currentPeriod.cycleKey
            )
        }

        val categoryMap = categoriesWithSubs.associateBy { it.category.id }
        val subcategoryMap = categoriesWithSubs
            .flatMap { it.subcategories }
            .associateBy { it.id }

        val totalCurrentSpent = currentTransactions.sumOf { it.amountCents }

        val topSubcategories = currentTransactions
            .groupBy { tx ->
                Triple(
                    tx.categoryId,
                    tx.subcategoryId,
                    tx.subcategoryId?.let { subcategoryMap[it]?.name } ?: "Sem subitem"
                )
            }
            .map { (key, items) ->
                val cat = key.first?.let { categoryMap[it]?.category }
                val spent = items.sumOf { it.amountCents }
                SubcategorySpendItem(
                    subcategoryId = key.second,
                    subcategoryName = key.third,
                    categoryName = cat?.name ?: "Sem categoria",
                    categoryIconKey = cat?.iconKey ?: "",
                    spentCents = spent,
                    sharePercent = calculateSharePercent(spent, totalCurrentSpent)
                )
            }
            .sortedByDescending { it.spentCents }

        val topMerchants = currentTransactions
            .groupBy { tx ->
                TextNormalizer.normalize(tx.merchantName)
                    .ifBlank { tx.merchantName.trim().lowercase() }
            }
            .map { (_, items) ->
                val displayName = items.first().merchantName.trim().ifEmpty { "Estabelecimento" }
                val spent = items.sumOf { it.amountCents }
                MerchantSpendItem(
                    merchantName = displayName,
                    spentCents = spent,
                    transactionCount = items.size,
                    sharePercent = calculateSharePercent(spent, totalCurrentSpent)
                )
            }
            .sortedByDescending { it.spentCents }
            .take(TOP_MERCHANTS_LIMIT)

        return AnalyticsOverview(
            monthlyOverview = monthlyOverview,
            monthlyHistory = monthlyHistory,
            topSubcategories = topSubcategories,
            topMerchants = topMerchants
        )
    }

    private fun calculateSharePercent(partCents: Long, totalCents: Long): Double {
        if (totalCents <= 0L || partCents <= 0L) return 0.0
        return (partCents.toDouble() * 100.0) / totalCents.toDouble()
    }

    private fun shortMonthLabel(cycleKey: String): String {
        val monthNumber = cycleKey.substringAfter("-", "").toIntOrNull()
        return if (monthNumber != null && monthNumber in 1..12) {
            SHORT_MONTH_LABELS[monthNumber - 1]
        } else {
            cycleKey
        }
    }

    companion object {
        const val HISTORY_MONTHS_COUNT = 6
        private const val TOP_MERCHANTS_LIMIT = 5
        private val SHORT_MONTH_LABELS = listOf(
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
        )
    }
}
