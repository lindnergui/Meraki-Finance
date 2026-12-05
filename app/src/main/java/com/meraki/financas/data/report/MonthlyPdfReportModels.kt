package com.meraki.financas.data.report

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.SubcategorySpendItem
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
    val transactions: List<PdfTransactionRow>
)

/**
 * Monta e pagina os dados puros do relatório mensal para que ordenação, rótulos e
 * quebras de página possam ser validados determinísticamente em testes JVM.
 */
object MonthlyPdfReportDataBuilder {

    private val DAY_MONTH_FORMATTER = DateTimeFormatter.ofPattern("dd/MM", Locale.US)
    private val GENERATED_AT_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.US)

    fun build(
        userName: String,
        overview: MonthlyBudgetOverview,
        categoriesWithSubcategories: List<CategoryWithSubcategories>,
        transactions: List<TransactionEntity>,
        topSubcategories: List<SubcategorySpendItem>,
        generatedAt: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MonthlyPdfReportData {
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
                    .format(DAY_MONTH_FORMATTER)
                val catName = tx.categoryId?.let { categoryMap[it]?.category?.name } ?: "Sem categoria"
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
                    merchantLabel = tx.merchantName.trim().ifEmpty { "Lançamento" },
                    installmentBadge = installmentBadge,
                    categoryLabel = combinedCategory,
                    amountCents = tx.amountCents
                )
            }

        return MonthlyPdfReportData(
            userName = userName.trim(),
            cycleKey = overview.period.cycleKey,
            cycleLabel = overview.period.labelPtBr,
            generatedAtLabel = generatedAt.format(GENERATED_AT_FORMATTER),
            totalIncomeCents = overview.totalIncomeCents,
            totalSpentCents = overview.totalSpentCents,
            remainingCents = overview.remainingCents,
            overallUsagePercent = overview.overallUsagePercent,
            categories = overview.categories,
            topSubcategories = topSubcategories.take(5),
            transactions = sortedRows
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
