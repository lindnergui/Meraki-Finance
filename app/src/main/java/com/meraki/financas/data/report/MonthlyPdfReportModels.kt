package com.meraki.financas.data.report

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.SubcategorySpendItem
import com.meraki.financas.domain.model.SupportedCurrency
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class PdfTransactionRow(
    val id: Long,
    val dateLabel: String,
    val merchantLabel: String,
    val installmentBadge: String?,
    val categoryLabel: String,
    val amountCents: Long
)

data class PdfReportLabels(
    val reportSubtitle: String,
    val issuedAtPrefix: String,
    val executiveSummaryTitle: String,
    val budgetedIncomeLabel: String,
    val totalSpentLabel: String,
    val availableBalanceLabel: String,
    val budgetUsageLabel: String,
    val categoryPerformanceTitle: String,
    val columnCategory: String,
    val columnType: String,
    val columnBudgeted: String,
    val columnSpent: String,
    val columnRemaining: String,
    val columnUsage: String,
    val typeGoal: String,
    val typeCap: String,
    val topSubcategoriesTitle: String,
    val transactionsTitle: String,
    val transactionsContinuedSuffix: String,
    val itemsCountUnit: String,
    val emptyTransactionsMessage: String,
    val continuationHintMessage: String,
    val columnDate: String,
    val columnMerchant: String,
    val columnCategorySub: String,
    val columnAmount: String,
    val footerLeftPrefix: String,
    val footerPageFormat: String
) {
    companion object {
        fun forLanguageTag(languageTag: String): PdfReportLabels =
            if (AppLanguage.isPortuguese(Locale.forLanguageTag(languageTag))) {
                PdfReportLabels(
                    reportSubtitle = "Relatório Financeiro Mensal",
                    issuedAtPrefix = "Emitido em",
                    executiveSummaryTitle = "Resumo Executivo",
                    budgetedIncomeLabel = "Renda Orçada",
                    totalSpentLabel = "Total Utilizado",
                    availableBalanceLabel = "Saldo Disponível",
                    budgetUsageLabel = "Uso do Orçamento",
                    categoryPerformanceTitle = "Desempenho por Categoria",
                    columnCategory = "Categoria",
                    columnType = "Tipo",
                    columnBudgeted = "Orçado",
                    columnSpent = "Utilizado",
                    columnRemaining = "Restante",
                    columnUsage = "Uso",
                    typeGoal = "Meta",
                    typeCap = "Teto",
                    topSubcategoriesTitle = "Principais Subcategorias",
                    transactionsTitle = "Extrato de Lançamentos",
                    transactionsContinuedSuffix = "continuação",
                    itemsCountUnit = "itens",
                    emptyTransactionsMessage = "Nenhum lançamento confirmado registrado neste ciclo financeiro.",
                    continuationHintMessage = "Os lançamentos detalhados deste ciclo iniciam na próxima página.",
                    columnDate = "Data",
                    columnMerchant = "Estabelecimento",
                    columnCategorySub = "Categoria / Subitem",
                    columnAmount = "Valor",
                    footerLeftPrefix = "Meraki Finance · 100% Offline · Gerado em",
                    footerPageFormat = "Página %d de %d"
                )
            } else {
                PdfReportLabels(
                    reportSubtitle = "Monthly Financial Report",
                    issuedAtPrefix = "Generated on",
                    executiveSummaryTitle = "Executive Summary",
                    budgetedIncomeLabel = "Budgeted Income",
                    totalSpentLabel = "Total Spent",
                    availableBalanceLabel = "Available Balance",
                    budgetUsageLabel = "Budget Usage",
                    categoryPerformanceTitle = "Performance by Category",
                    columnCategory = "Category",
                    columnType = "Type",
                    columnBudgeted = "Budgeted",
                    columnSpent = "Spent",
                    columnRemaining = "Remaining",
                    columnUsage = "Usage",
                    typeGoal = "Goal",
                    typeCap = "Cap",
                    topSubcategoriesTitle = "Top Subcategories",
                    transactionsTitle = "Transactions Statement",
                    transactionsContinuedSuffix = "continued",
                    itemsCountUnit = "items",
                    emptyTransactionsMessage = "No confirmed transactions recorded in this billing cycle.",
                    continuationHintMessage = "Detailed transactions for this cycle start on the next page.",
                    columnDate = "Date",
                    columnMerchant = "Merchant",
                    columnCategorySub = "Category / Subcategory",
                    columnAmount = "Amount",
                    footerLeftPrefix = "Meraki Finance · 100% Offline · Generated on",
                    footerPageFormat = "Page %d of %d"
                )
            }
    }
}

data class MonthlyPdfReportData(
    val userName: String,
    val cycleKey: String,
    val cycleLabel: String,
    val generatedAtLabel: String,
    val totalIncomeCents: Long,
    val totalSpentCents: Long,
    val remainingCents: Long,
    val overallUsagePercent: Double,
    val categories: List<CategoryBudgetSummary>,
    val topSubcategories: List<SubcategorySpendItem>,
    val transactions: List<PdfTransactionRow>,
    val currency: SupportedCurrency = SupportedCurrency.BRL,
    val languageTag: String = "pt-BR"
)

/**
 * Monta e pagina os dados puros do relatório mensal para que ordenação, rótulos e
 * quebras de página possam ser validados determinísticamente em testes JVM.
 */
object MonthlyPdfReportDataBuilder {

    private val DAY_MONTH_PT_FORMATTER = DateTimeFormatter.ofPattern("dd/MM", Locale.US)
    private val DAY_MONTH_EN_FORMATTER = DateTimeFormatter.ofPattern("MMM dd", Locale.ENGLISH)
    private val GENERATED_AT_PT_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.US)
    private val GENERATED_AT_EN_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' HH:mm", Locale.ENGLISH)

    fun build(
        userName: String,
        overview: MonthlyBudgetOverview,
        categoriesWithSubcategories: List<CategoryWithSubcategories>,
        transactions: List<TransactionEntity>,
        topSubcategories: List<SubcategorySpendItem>,
        generatedAt: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.forLanguageTag("pt-BR")
    ): MonthlyPdfReportData {
        val isPt = AppLanguage.isPortuguese(locale)
        val dayFormatter = if (isPt) DAY_MONTH_PT_FORMATTER else DAY_MONTH_EN_FORMATTER
        val generatedAtFormatter = if (isPt) GENERATED_AT_PT_FORMATTER else GENERATED_AT_EN_FORMATTER
        val uncategorizedLabel = if (isPt) "Sem categoria" else "Uncategorized"
        val defaultMerchantLabel = if (isPt) "Lançamento" else "Transaction"

        val categoryMap = categoriesWithSubcategories.associateBy { it.category.id }
        val subcategoryMap = categoriesWithSubcategories
            .flatMap { it.subcategories }
            .associateBy { it.id }

        val sortedRows = transactions
            .sortedWith(
                compareByDescending<TransactionEntity> { it.timestamp }
                    .thenByDescending { it.id }
            )
            .map { tx ->
                val dateLabel = Instant.ofEpochMilli(tx.timestamp)
                    .atZone(zoneId)
                    .toLocalDate()
                    .format(dayFormatter)
                val catName = tx.categoryId?.let { categoryMap[it]?.category?.name } ?: uncategorizedLabel
                val subName = tx.subcategoryId?.let { subcategoryMap[it]?.name }
                val combinedCategory = if (!subName.isNullOrBlank()) "$catName / $subName" else catName
                val installmentBadge = if (
                    tx.installmentNumber != null &&
                    tx.installmentTotal != null &&
                    tx.installmentTotal > 1
                ) {
                    "${tx.installmentNumber}/${tx.installmentTotal}"
                } else {
                    null
                }

                PdfTransactionRow(
                    id = tx.id,
                    dateLabel = dateLabel,
                    merchantLabel = tx.merchantName.trim().ifEmpty { defaultMerchantLabel },
                    installmentBadge = installmentBadge,
                    categoryLabel = combinedCategory,
                    amountCents = tx.amountCents
                )
            }

        return MonthlyPdfReportData(
            userName = userName.trim(),
            cycleKey = overview.period.cycleKey,
            cycleLabel = overview.period.label,
            generatedAtLabel = generatedAt.format(generatedAtFormatter),
            totalIncomeCents = overview.totalIncomeCents,
            totalSpentCents = overview.totalSpentCents,
            remainingCents = overview.remainingCents,
            overallUsagePercent = overview.overallUsagePercent,
            categories = overview.categories,
            topSubcategories = topSubcategories.take(5),
            transactions = sortedRows,
            currency = overview.currency,
            languageTag = if (isPt) "pt-BR" else "en"
        )
    }

    /**
     * Divide os índices de [transactions] em fatias por página respeitando capacidades da primeira página
     * e das páginas de continuação.
     */
    fun paginateTransactions(
        totalTransactions: Int,
        firstPageRowsCapacity: Int,
        continuationPageRowsCapacity: Int
    ): List<IntRange> {
        if (totalTransactions <= 0) return emptyList()
        val safeFirst = firstPageRowsCapacity.coerceAtLeast(0)
        val safeCont = continuationPageRowsCapacity.coerceAtLeast(1)

        val pages = mutableListOf<IntRange>()
        var cursor = 0

        if (safeFirst > 0) {
            val end = minOf(totalTransactions, safeFirst)
            pages += 0 until end
            cursor = end
        }

        while (cursor < totalTransactions) {
            val end = minOf(totalTransactions, cursor + safeCont)
            pages += cursor until end
            cursor = end
        }

        return pages
    }
}
