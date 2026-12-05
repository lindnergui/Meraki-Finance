package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AnalyticsOverview
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.FutureInstallmentMonth
import com.meraki.financas.domain.model.MerchantSpendItem
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.MonthlyHistoryPoint
import com.meraki.financas.domain.model.SubcategorySpendItem
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.domain.util.CyclePaceCalculator
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveAnalyticsUseCase(
    private val observeMonthlyBudgetUseCase: ObserveMonthlyBudgetUseCase,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    operator fun invoke(
        referenceDate: LocalDate = currentDateProvider?.today() ?: dateProvider()
    ): Flow<AnalyticsOverview> {
        val todayFlow = currentDateProvider?.currentDate ?: flowOf(dateProvider())
        return combine(budgetRepository.settingsFlow, todayFlow) { settings, today ->
            settings to today
        }.flatMapLatest { (settings, today) ->
            val zoneId = zoneIdProvider()
            val locale = localeProvider()
            val selectedPeriod = BillingCycleCalculator.calculate(
                referenceDate = referenceDate,
                billingCycleStartDay = settings.billingCycleStartDay,
                zoneId = zoneId,
                mode = settings.billingCycleMode,
                businessDay = settings.billingCycleBusinessDay,
                locale = locale
            )
            observeAnalyticsForPeriod(
                selectedPeriod = selectedPeriod,
                today = today,
                settings = settings,
                zoneId = zoneId,
                locale = locale
            )
        }
    }

    fun observeForOffset(monthOffset: Int): Flow<AnalyticsOverview> {
        val todayFlow = currentDateProvider?.currentDate ?: flowOf(dateProvider())
        return combine(budgetRepository.settingsFlow, todayFlow) { settings, today ->
            settings to today
        }.flatMapLatest { (settings, today) ->
            val zoneId = zoneIdProvider()
            val locale = localeProvider()
            val selectedPeriod = BillingCycleCalculator.calculateForOffset(
                today = today,
                monthOffset = monthOffset,
                mode = settings.billingCycleMode,
                fixedDay = settings.billingCycleStartDay,
                businessDay = settings.billingCycleBusinessDay,
                zoneId = zoneId,
                locale = locale
            )
            observeAnalyticsForPeriod(
                selectedPeriod = selectedPeriod,
                today = today,
                settings = settings,
                zoneId = zoneId,
                locale = locale
            )
        }
    }

    private fun observeAnalyticsForPeriod(
        selectedPeriod: BillingCyclePeriod,
        today: LocalDate,
        settings: BudgetSettings,
        zoneId: ZoneId,
        locale: Locale
    ): Flow<AnalyticsOverview> {
        val selectedYearMonth = YearMonth.from(selectedPeriod.startDate)
        val historyPeriods = (HISTORY_MONTHS_COUNT - 1 downTo 0).map { monthsBack ->
            BillingCycleCalculator.calculateForYearMonth(
                yearMonth = selectedYearMonth.minusMonths(monthsBack.toLong()),
                mode = settings.billingCycleMode,
                fixedDay = settings.billingCycleStartDay,
                businessDay = settings.billingCycleBusinessDay,
                zoneId = zoneId,
                locale = locale
            )
        }
        val oldestStartMillis = historyPeriods.first().startMillis
        val latestEndMillis = historyPeriods.last().endMillis

        val futurePeriods = (1..FUTURE_INSTALLMENTS_MONTHS_COUNT).map { monthsAhead ->
            BillingCycleCalculator.calculateForYearMonth(
                yearMonth = selectedYearMonth.plusMonths(monthsAhead.toLong()),
                mode = settings.billingCycleMode,
                fixedDay = settings.billingCycleStartDay,
                businessDay = settings.billingCycleBusinessDay,
                zoneId = zoneId,
                locale = locale
            )
        }
        val futureStartMillis = futurePeriods.first().startMillis
        val futureEndMillis = futurePeriods.last().endMillis

        val cyclePace = CyclePaceCalculator.calculate(
            period = selectedPeriod,
            today = today,
            zoneId = zoneId
        )

        return combine(
            observeMonthlyBudgetUseCase.observePeriodOverview(
                period = selectedPeriod,
                cyclePace = cyclePace,
                settings = settings
            ),
            budgetRepository.observeCategoriesWithSubcategories(),
            transactionRepository.observeConfirmedInPeriod(
                startMillis = oldestStartMillis,
                endMillis = latestEndMillis
            ),
            transactionRepository.observeConfirmedInstallmentsInRange(
                startMillis = futureStartMillis,
                endMillis = futureEndMillis
            )
        ) { monthlyOverview, categoriesWithSubs, historyTransactions, futureInstallments ->
            buildAnalyticsOverview(
                monthlyOverview = monthlyOverview,
                historyPeriods = historyPeriods,
                futurePeriods = futurePeriods,
                categoriesWithSubs = categoriesWithSubs,
                historyTransactions = historyTransactions,
                futureInstallmentTransactions = futureInstallments,
                locale = locale
            )
        }
    }

    private fun buildAnalyticsOverview(
        monthlyOverview: MonthlyBudgetOverview,
        historyPeriods: List<BillingCyclePeriod>,
        futurePeriods: List<BillingCyclePeriod>,
        categoriesWithSubs: List<CategoryWithSubcategories>,
        historyTransactions: List<TransactionEntity>,
        futureInstallmentTransactions: List<TransactionEntity>,
        locale: Locale
    ): AnalyticsOverview {
        val isPt = AppLanguage.isPortuguese(locale)
        val emptySubcategoryLabel = if (isPt) "Sem subitem" else "No subcategory"
        val uncategorizedLabel = if (isPt) "Sem categoria" else "Uncategorized"
        val defaultMerchantLabel = if (isPt) "Estabelecimento" else "Merchant"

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
                shortLabel = shortMonthLabel(period.cycleKey, locale),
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
                    tx.subcategoryId?.let { subcategoryMap[it]?.name } ?: emptySubcategoryLabel
                )
            }
            .map { (key, items) ->
                val cat = key.first?.let { categoryMap[it]?.category }
                val spent = items.sumOf { it.amountCents }
                SubcategorySpendItem(
                    subcategoryId = key.second,
                    subcategoryName = key.third,
                    categoryName = cat?.name ?: uncategorizedLabel,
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
                val displayName = items.first().merchantName.trim().ifEmpty { defaultMerchantLabel }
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

        val futureInstallments = futurePeriods.mapNotNull { period ->
            val periodInstallments = futureInstallmentTransactions.filter { tx ->
                tx.timestamp >= period.startMillis && tx.timestamp < period.endMillis
            }
            val totalCents = periodInstallments.sumOf { it.amountCents }
            if (totalCents <= 0L) {
                null
            } else {
                FutureInstallmentMonth(
                    period = period,
                    shortLabel = shortMonthLabel(period.cycleKey, locale),
                    installmentsCount = periodInstallments.size,
                    totalCents = totalCents
                )
            }
        }

        return AnalyticsOverview(
            monthlyOverview = monthlyOverview,
            monthlyHistory = monthlyHistory,
            topSubcategories = topSubcategories,
            topMerchants = topMerchants,
            futureInstallments = futureInstallments
        )
    }

    private fun calculateSharePercent(partCents: Long, totalCents: Long): Double {
        if (totalCents <= 0L || partCents <= 0L) return 0.0
        return (partCents.toDouble() * 100.0) / totalCents.toDouble()
    }

    private fun shortMonthLabel(cycleKey: String, locale: Locale): String {
        val monthNumber = cycleKey.substringAfter("-", "").toIntOrNull()
        return if (monthNumber != null && monthNumber in 1..12) {
            BillingCycleCalculator.formatShortMonth(monthNumber, locale, capitalized = true)
        } else {
            cycleKey
        }
    }

    companion object {
        const val HISTORY_MONTHS_COUNT = 6
        const val FUTURE_INSTALLMENTS_MONTHS_COUNT = 6
        private const val TOP_MERCHANTS_LIMIT = 5
    }
}
