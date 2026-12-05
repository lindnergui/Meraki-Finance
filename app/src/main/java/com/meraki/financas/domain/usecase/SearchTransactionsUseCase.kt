package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

enum class TransactionPeriodFilter(val label: String) {
    CURRENT_CYCLE("Ciclo atual"),
    LAST_30_DAYS("Últimos 30 dias"),
    LAST_90_DAYS("Últimos 90 dias"),
    ALL("Tudo")
}

enum class TransactionOriginFilter(val label: String) {
    ALL("Todas"),
    NOTIFICATION("Notificações"),
    MANUAL("Manuais")
}

enum class TransactionSortOrder(val label: String) {
    NEWEST_FIRST("Mais recentes"),
    HIGHEST_AMOUNT("Maior valor"),
    LOWEST_AMOUNT("Menor valor")
}

data class TransactionSearchFilter(
    val query: String = "",
    val period: TransactionPeriodFilter = TransactionPeriodFilter.CURRENT_CYCLE,
    val categoryId: Long? = null,
    val origin: TransactionOriginFilter = TransactionOriginFilter.ALL,
    val sortOrder: TransactionSortOrder = TransactionSortOrder.NEWEST_FIRST
)

data class EnrichedTransaction(
    val transaction: TransactionEntity,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorHex: String?,
    val subcategoryName: String?
)

data class TransactionDateGroup(
    val date: LocalDate,
    val headerLabel: String,
    val totalCents: Long,
    val items: List<EnrichedTransaction>
)

data class TransactionSearchResult(
    val items: List<EnrichedTransaction>,
    val dateGroups: List<TransactionDateGroup>,
    val totalCount: Int,
    val totalAmountCents: Long,
    val categoriesWithSubcategories: List<CategoryWithSubcategories>,
    val currentCycleLabel: String
)

/**
 * Pesquisa, filtra, ordena e agrupa por data todos os lançamentos confirmados de forma reativa.
 */
class SearchTransactionsUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    operator fun invoke(filterFlow: Flow<TransactionSearchFilter>): Flow<TransactionSearchResult> =
        combine(
            transactionRepository.observeAllConfirmed(),
            budgetRepository.observeCategoriesWithSubcategories(),
            budgetRepository.settingsFlow,
            filterFlow,
            currentDateProvider?.currentDate ?: flowOf(dateProvider())
        ) { confirmedTransactions, categoriesWithSubs, settings, filter, today ->
            filterAndGroup(
                transactions = confirmedTransactions,
                categoriesWithSubcategories = categoriesWithSubs,
                billingCycleStartDay = settings.billingCycleStartDay,
                filter = filter,
                today = today,
                zoneId = zoneIdProvider(),
                billingCycleMode = settings.billingCycleMode,
                billingCycleBusinessDay = settings.billingCycleBusinessDay,
                locale = localeProvider()
            )
        }

    companion object {
        fun filterAndGroup(
            transactions: List<TransactionEntity>,
            categoriesWithSubcategories: List<CategoryWithSubcategories>,
            billingCycleStartDay: Int,
            filter: TransactionSearchFilter,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
            billingCycleMode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
            billingCycleBusinessDay: Int = BillingCycleCalculator.DEFAULT_BUSINESS_DAY,
            locale: Locale = Locale.getDefault()
        ): TransactionSearchResult {
            val isPt = AppLanguage.isPortuguese(locale)
            val uncategorizedLabel = if (isPt) "Sem categoria" else "Uncategorized"
            val categoryMap = categoriesWithSubcategories.associateBy { it.category.id }
            val subcategoryMap = categoriesWithSubcategories
                .flatMap { it.subcategories }
                .associateBy { it.id }

            val currentCyclePeriod = BillingCycleCalculator.calculate(
                referenceDate = today,
                billingCycleStartDay = billingCycleStartDay,
                zoneId = zoneId,
                mode = billingCycleMode,
                businessDay = billingCycleBusinessDay,
                locale = locale
            )

            val periodBounds: Pair<Long, Long>? = when (filter.period) {
                TransactionPeriodFilter.CURRENT_CYCLE ->
                    currentCyclePeriod.startMillis to currentCyclePeriod.endMillis

                TransactionPeriodFilter.LAST_30_DAYS -> {
                    val start = today.minusDays(29).atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                    start to end
                }

                TransactionPeriodFilter.LAST_90_DAYS -> {
                    val start = today.minusDays(89).atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                    start to end
                }

                TransactionPeriodFilter.ALL -> null
            }

            val normalizedQuery = TextNormalizer.normalize(filter.query)

            val enrichedFiltered = transactions
                .asSequence()
                .filter { tx ->
                    periodBounds == null ||
                        (tx.timestamp >= periodBounds.first && tx.timestamp < periodBounds.second)
                }
                .filter { tx ->
                    filter.categoryId == null || tx.categoryId == filter.categoryId
                }
                .filter { tx ->
                    when (filter.origin) {
                        TransactionOriginFilter.ALL -> true
                        TransactionOriginFilter.NOTIFICATION -> tx.origin == TransactionOrigin.NOTIFICATION
                        TransactionOriginFilter.MANUAL -> tx.origin == TransactionOrigin.MANUAL
                    }
                }
                .map { tx ->
                    val cat = tx.categoryId?.let { categoryMap[it]?.category }
                    val sub = tx.subcategoryId?.let { subcategoryMap[it] }
                    EnrichedTransaction(
                        transaction = tx,
                        categoryName = cat?.name ?: uncategorizedLabel,
                        categoryIconKey = cat?.iconKey ?: "category",
                        categoryColorHex = cat?.colorHex,
                        subcategoryName = sub?.name
                    )
                }
                .filter { item ->
                    if (normalizedQuery.isEmpty()) {
                        true
                    } else {
                        val searchableText = buildString {
                            append(item.transaction.merchantName)
                            append(' ')
                            append(item.transaction.notes.orEmpty())
                            append(' ')
                            append(item.categoryName)
                            append(' ')
                            append(item.subcategoryName.orEmpty())
                        }
                        TextNormalizer.normalize(searchableText).contains(normalizedQuery)
                    }
                }
                .toList()

            val sortedItems = when (filter.sortOrder) {
                TransactionSortOrder.NEWEST_FIRST -> enrichedFiltered.sortedWith(
                    compareByDescending<EnrichedTransaction> { it.transaction.timestamp }
                        .thenByDescending { it.transaction.id }
                )

                TransactionSortOrder.HIGHEST_AMOUNT -> enrichedFiltered.sortedWith(
                    compareByDescending<EnrichedTransaction> { it.transaction.amountCents }
                        .thenByDescending { it.transaction.timestamp }
                )

                TransactionSortOrder.LOWEST_AMOUNT -> enrichedFiltered.sortedWith(
                    compareBy<EnrichedTransaction> { it.transaction.amountCents }
                        .thenByDescending { it.transaction.timestamp }
                )
            }

            val dateGroups = sortedItems
                .groupBy { item ->
                    Instant.ofEpochMilli(item.transaction.timestamp)
                        .atZone(zoneId)
                        .toLocalDate()
                }
                .entries
                .sortedByDescending { it.key }
                .map { (date, itemsOnDate) ->
                    TransactionDateGroup(
                        date = date,
                        headerLabel = formatDateGroupHeader(date, today, locale),
                        totalCents = itemsOnDate.sumOf { it.transaction.amountCents },
                        items = itemsOnDate
                    )
                }

            return TransactionSearchResult(
                items = sortedItems,
                dateGroups = dateGroups,
                totalCount = sortedItems.size,
                totalAmountCents = sortedItems.sumOf { it.transaction.amountCents },
                categoriesWithSubcategories = categoriesWithSubcategories,
                currentCycleLabel = currentCyclePeriod.label
            )
        }

        fun formatDateGroupHeader(
            date: LocalDate,
            today: LocalDate,
            locale: Locale = Locale.getDefault()
        ): String {
            val isPt = AppLanguage.isPortuguese(locale)
            val shortMonth = BillingCycleCalculator.formatShortMonth(
                monthNumber = date.monthValue,
                locale = locale,
                capitalized = !isPt
            )
            return if (isPt) {
                when (date) {
                    today -> "Hoje · %02d %s".format(Locale.US, date.dayOfMonth, shortMonth)
                    today.minusDays(1) -> "Ontem · %02d %s".format(Locale.US, date.dayOfMonth, shortMonth)
                    else -> "%02d %s %04d".format(Locale.US, date.dayOfMonth, shortMonth, date.year)
                }
            } else {
                when (date) {
                    today -> "Today · %s %02d".format(Locale.US, shortMonth, date.dayOfMonth)
                    today.minusDays(1) -> "Yesterday · %s %02d".format(Locale.US, shortMonth, date.dayOfMonth)
                    else -> "%s %02d, %04d".format(Locale.US, shortMonth, date.dayOfMonth, date.year)
                }
            }
        }
    }
}
