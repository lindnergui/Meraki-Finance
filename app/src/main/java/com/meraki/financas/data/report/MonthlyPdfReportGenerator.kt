package com.meraki.financas.data.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import java.io.OutputStream
import java.util.Locale
import kotlin.math.ceil

/**
 * Gerador nativo de relatório mensal em PDF (A4, 595 x 842 pt) usando exclusivamente
 * [PdfDocument] e [Canvas] do Android sem bibliotecas externas.
 */
class MonthlyPdfReportGenerator {

    fun generate(data: MonthlyPdfReportData, outputStream: OutputStream) {
        val pdfDocument = PdfDocument()
        try {
            val labels = PdfReportLabels.forLanguageTag(data.languageTag)
            val locale = Locale.forLanguageTag(data.languageTag)
            val paints = PdfPaints()
            val page1Layout = estimateFirstPageRemainingHeight(data)
            val firstPageCapacity = if (page1Layout > TABLE_MIN_BLOCK_HEIGHT) {
                ((page1Layout - SECTION_HEADER_HEIGHT - TABLE_HEADER_HEIGHT) / TX_ROW_HEIGHT)
                    .toInt()
                    .coerceAtLeast(0)
            } else {
                0
            }
            val continuationCapacity =
                ((CONTENT_BOTTOM_Y - CONTINUATION_TOP_Y - SECTION_HEADER_HEIGHT - TABLE_HEADER_HEIGHT) / TX_ROW_HEIGHT)
                    .toInt()
                    .coerceAtLeast(1)

            val txPages = MonthlyPdfReportDataBuilder.paginateTransactions(
                totalTransactions = data.transactions.size,
                firstPageRowsCapacity = firstPageCapacity,
                continuationPageRowsCapacity = continuationCapacity
            )

            // Se existem transações que não couberam na pág 1 (firstPageCapacity == 0),
            // a primeira fatia começa apenas na página 2.
            val hasTxOnPage1 = firstPageCapacity > 0 && data.transactions.isNotEmpty()
            val extraPages = if (hasTxOnPage1) {
                txPages.drop(1)
            } else {
                txPages
            }
            val totalPages = 1 + extraPages.size

            // --- Página 1 ---
            val pageInfo1 = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page1 = pdfDocument.startPage(pageInfo1)
            val canvas1 = page1.canvas
            var y = drawFirstPageHeader(canvas1, data, labels, paints)
            y = drawExecutiveSummary(canvas1, data, y, labels, locale, paints)
            y = drawCategoriesSection(canvas1, data, y, labels, locale, paints)
            if (data.topSubcategories.isNotEmpty()) {
                y = drawSubcategoriesSection(canvas1, data, y, labels, locale, paints)
            }

            val firstTxRange = txPages.firstOrNull()
            if (data.transactions.isEmpty()) {
                drawEmptyTransactionsNote(canvas1, y, labels, paints)
            } else if (hasTxOnPage1 && firstTxRange != null) {
                drawTransactionsTableSlice(
                    canvas = canvas1,
                    rows = data.transactions.slice(firstTxRange),
                    startY = y,
                    title = "${labels.transactionsTitle} (${data.transactions.size})",
                    currency = data.currency,
                    labels = labels,
                    paints = paints
                )
            } else {
                drawContinuationHint(canvas1, y, data.transactions.size, labels, paints)
            }
            drawFooter(canvas1, data.generatedAtLabel, 1, totalPages, labels, paints)
            pdfDocument.finishPage(page1)

            // --- Páginas de continuação ---
            extraPages.forEachIndexed { extraIdx, range ->
                val pageNumber = extraIdx + 2
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = pdfDocument.startPage(info)
                val canvas = page.canvas
                val contY = drawContinuationHeader(canvas, data, paints)
                drawTransactionsTableSlice(
                    canvas = canvas,
                    rows = data.transactions.slice(range),
                    startY = contY,
                    title = "${labels.transactionsTitle} (${labels.transactionsContinuedSuffix})",
                    currency = data.currency,
                    labels = labels,
                    paints = paints
                )
                drawFooter(canvas, data.generatedAtLabel, pageNumber, totalPages, labels, paints)
                pdfDocument.finishPage(page)
            }

            pdfDocument.writeTo(outputStream)
        } finally {
            pdfDocument.close()
        }
    }

    private fun estimateFirstPageRemainingHeight(data: MonthlyPdfReportData): Float {
        var usedY = HEADER_HEIGHT + 18f
        usedY += SUMMARY_BLOCK_HEIGHT + 18f
        val categoryBlockHeight = SECTION_HEADER_HEIGHT + 16f + (data.categories.size * CATEGORY_ROW_HEIGHT) + 14f
        usedY += categoryBlockHeight
        if (data.topSubcategories.isNotEmpty()) {
            val subRows = ceil(data.topSubcategories.size / 2.0).toInt().coerceAtLeast(1)
            usedY += SECTION_HEADER_HEIGHT + (subRows * 18f) + 14f
        }
        return CONTENT_BOTTOM_Y - usedY
    }

    private fun drawFirstPageHeader(
        canvas: Canvas,
        data: MonthlyPdfReportData,
        labels: PdfReportLabels,
        paints: PdfPaints
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), HEADER_HEIGHT, paints.headerBg)
        canvas.drawRect(0f, HEADER_HEIGHT - 4f, PAGE_WIDTH.toFloat(), HEADER_HEIGHT, paints.limeAccent)

        canvas.drawText("MERAKI FINANCE", MARGIN_X, 34f, paints.headerBrand)
        canvas.drawText(labels.reportSubtitle, MARGIN_X, 56f, paints.headerTitle)

        val metaRight = buildString {
            append(data.cycleLabel)
            if (data.userName.isNotBlank()) {
                append(" · ")
                append(data.userName)
            }
        }
        paints.headerMeta.textAlign = Paint.Align.RIGHT
        canvas.drawText(metaRight, PAGE_WIDTH - MARGIN_X, 36f, paints.headerMeta)
        canvas.drawText("${labels.issuedAtPrefix} ${data.generatedAtLabel}", PAGE_WIDTH - MARGIN_X, 56f, paints.headerSubMeta)
        paints.headerMeta.textAlign = Paint.Align.LEFT

        return HEADER_HEIGHT + 18f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        data: MonthlyPdfReportData,
        paints: PdfPaints
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 48f, paints.headerBg)
        canvas.drawRect(0f, 45f, PAGE_WIDTH.toFloat(), 48f, paints.limeAccent)
        canvas.drawText("MERAKI FINANCE · ${data.cycleLabel}", MARGIN_X, 30f, paints.headerBrand)
        return CONTINUATION_TOP_Y
    }

    private fun drawExecutiveSummary(
        canvas: Canvas,
        data: MonthlyPdfReportData,
        startY: Float,
        labels: PdfReportLabels,
        locale: Locale,
        paints: PdfPaints
    ): Float {
        canvas.drawText(labels.executiveSummaryTitle, MARGIN_X, startY + 12f, paints.sectionTitle)
        val top = startY + 20f
        val gap = 8f
        val boxWidth = (CONTENT_WIDTH - (gap * 3)) / 4f
        val boxHeight = SUMMARY_BLOCK_HEIGHT - 20f

        val cards = listOf(
            Triple(labels.budgetedIncomeLabel, CurrencyFormatter.formatCents(data.totalIncomeCents, data.currency), COLOR_DARK_TEXT),
            Triple(labels.totalSpentLabel, CurrencyFormatter.formatCents(data.totalSpentCents, data.currency), COLOR_DARK_TEXT),
            Triple(
                labels.availableBalanceLabel,
                CurrencyFormatter.formatCents(data.remainingCents, data.currency),
                if (data.remainingCents < 0L) COLOR_CRITICAL else COLOR_POSITIVE_DARK
            ),
            Triple(labels.budgetUsageLabel, CurrencyFormatter.formatPercentage(data.overallUsagePercent, locale = locale), COLOR_DARK_TEXT)
        )

        cards.forEachIndexed { index, (label, value, valueColor) ->
            val left = MARGIN_X + (index * (boxWidth + gap))
            val rect = RectF(left, top, left + boxWidth, top + boxHeight)
            canvas.drawRoundRect(rect, 8f, 8f, paints.cardBg)
            canvas.drawRoundRect(rect, 8f, 8f, paints.cardStroke)

            canvas.drawText(label, left + 10f, top + 18f, paints.cardLabel)
            paints.cardValue.color = valueColor
            canvas.drawText(truncateText(value, paints.cardValue, boxWidth - 20f), left + 10f, top + 38f, paints.cardValue)
        }

        return startY + SUMMARY_BLOCK_HEIGHT + 18f
    }

    private fun drawCategoriesSection(
        canvas: Canvas,
        data: MonthlyPdfReportData,
        startY: Float,
        labels: PdfReportLabels,
        locale: Locale,
        paints: PdfPaints
    ): Float {
        canvas.drawText(labels.categoryPerformanceTitle, MARGIN_X, startY + 12f, paints.sectionTitle)
        var y = startY + SECTION_HEADER_HEIGHT

        // Cabeçalho da tabela de categorias
        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 16f, paints.tableHeaderBg)
        canvas.drawText(labels.columnCategory, MARGIN_X + 6f, y + 11f, paints.tableHeaderText)
        canvas.drawText(labels.columnType, MARGIN_X + 162f, y + 11f, paints.tableHeaderText)
        paints.tableHeaderText.textAlign = Paint.Align.RIGHT
        canvas.drawText(labels.columnBudgeted, MARGIN_X + 265f, y + 11f, paints.tableHeaderText)
        canvas.drawText(labels.columnSpent, MARGIN_X + 345f, y + 11f, paints.tableHeaderText)
        canvas.drawText(labels.columnRemaining, MARGIN_X + 425f, y + 11f, paints.tableHeaderText)
        canvas.drawText(labels.columnUsage, PAGE_WIDTH - MARGIN_X - 6f, y + 11f, paints.tableHeaderText)
        paints.tableHeaderText.textAlign = Paint.Align.LEFT
        y += 18f

        data.categories.forEach { summary ->
            val typeLabel = if (summary.category.type == CategoryType.GOAL) labels.typeGoal else labels.typeCap
            val barColor = when {
                summary.category.type == CategoryType.GOAL -> COLOR_OLIVE
                summary.alertLevel == BudgetAlertLevel.EXCEEDED_100 -> COLOR_CRITICAL
                summary.alertLevel == BudgetAlertLevel.WARNING_80 -> COLOR_WARNING
                else -> COLOR_OLIVE
            }
            val remainingText = CurrencyFormatter.formatCents(summary.remainingCents, data.currency)

            canvas.drawText(
                truncateText(summary.category.name, paints.bodyText, 150f),
                MARGIN_X + 6f,
                y + 12f,
                paints.bodyText
            )
            canvas.drawText(typeLabel, MARGIN_X + 162f, y + 12f, paints.mutedText)

            paints.bodyText.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                CurrencyFormatter.formatCents(summary.allocatedCents, data.currency),
                MARGIN_X + 265f,
                y + 12f,
                paints.bodyText
            )
            canvas.drawText(
                CurrencyFormatter.formatCents(summary.spentCents, data.currency),
                MARGIN_X + 345f,
                y + 12f,
                paints.bodyText
            )
            paints.bodyText.color = if (summary.remainingCents < 0L) COLOR_CRITICAL else COLOR_DARK_TEXT
            canvas.drawText(remainingText, MARGIN_X + 425f, y + 12f, paints.bodyText)
            paints.bodyText.color = COLOR_DARK_TEXT
            canvas.drawText(
                CurrencyFormatter.formatPercentage(summary.usagePercent, locale = locale),
                PAGE_WIDTH - MARGIN_X - 6f,
                y + 12f,
                paints.bodyText
            )
            paints.bodyText.textAlign = Paint.Align.LEFT

            // Barra de progresso desenhada no Canvas
            val barTop = y + 17f
            val barTrack = RectF(MARGIN_X + 6f, barTop, PAGE_WIDTH - MARGIN_X - 6f, barTop + 4f)
            canvas.drawRoundRect(barTrack, 2f, 2f, paints.barTrack)
            val rawRatio = summary.usageRatio
            val ratio = if (rawRatio.isFinite()) rawRatio.coerceIn(0f, 1f) else 0f
            if (ratio > 0f) {
                paints.barFill.color = barColor
                val fillRight = barTrack.left + (barTrack.width() * ratio)
                canvas.drawRoundRect(
                    RectF(barTrack.left, barTop, fillRight, barTop + 4f),
                    2f,
                    2f,
                    paints.barFill
                )
            }

            canvas.drawLine(MARGIN_X, y + CATEGORY_ROW_HEIGHT - 1f, PAGE_WIDTH - MARGIN_X, y + CATEGORY_ROW_HEIGHT - 1f, paints.rowDivider)
            y += CATEGORY_ROW_HEIGHT
        }

        return y + 14f
    }

    private fun drawSubcategoriesSection(
        canvas: Canvas,
        data: MonthlyPdfReportData,
        startY: Float,
        labels: PdfReportLabels,
        locale: Locale,
        paints: PdfPaints
    ): Float {
        canvas.drawText(labels.topSubcategoriesTitle, MARGIN_X, startY + 12f, paints.sectionTitle)
        var y = startY + SECTION_HEADER_HEIGHT
        val colWidth = (CONTENT_WIDTH - 16f) / 2f

        data.topSubcategories.chunked(2).forEach { pair ->
            pair.forEachIndexed { idx, item ->
                val x = MARGIN_X + idx * (colWidth + 16f)
                val leftText = "${item.subcategoryName} (${item.categoryName})"
                val valueText = "${CurrencyFormatter.formatCents(item.spentCents, data.currency)} · ${CurrencyFormatter.formatPercentage(item.sharePercent, locale = locale)}"
                canvas.drawText(truncateText(leftText, paints.mutedText, colWidth - 95f), x, y + 11f, paints.mutedText)
                paints.bodyText.textAlign = Paint.Align.RIGHT
                canvas.drawText(valueText, x + colWidth, y + 11f, paints.bodyText)
                paints.bodyText.textAlign = Paint.Align.LEFT
            }
            y += 18f
        }

        return y + 14f
    }

    private fun drawEmptyTransactionsNote(
        canvas: Canvas,
        startY: Float,
        labels: PdfReportLabels,
        paints: PdfPaints
    ) {
        canvas.drawText(labels.transactionsTitle, MARGIN_X, startY + 12f, paints.sectionTitle)
        canvas.drawText(
            labels.emptyTransactionsMessage,
            MARGIN_X,
            startY + 32f,
            paints.mutedText
        )
    }

    private fun drawContinuationHint(
        canvas: Canvas,
        startY: Float,
        totalTransactions: Int,
        labels: PdfReportLabels,
        paints: PdfPaints
    ) {
        canvas.drawText(
            "${labels.transactionsTitle} ($totalTransactions ${labels.itemsCountUnit})",
            MARGIN_X,
            startY + 12f,
            paints.sectionTitle
        )
        canvas.drawText(
            labels.continuationHintMessage,
            MARGIN_X,
            startY + 30f,
            paints.mutedText
        )
    }

    private fun drawTransactionsTableSlice(
        canvas: Canvas,
        rows: List<PdfTransactionRow>,
        startY: Float,
        title: String,
        currency: SupportedCurrency,
        labels: PdfReportLabels,
        paints: PdfPaints
    ) {
        canvas.drawText(title, MARGIN_X, startY + 12f, paints.sectionTitle)
        var y = startY + SECTION_HEADER_HEIGHT

        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + TABLE_HEADER_HEIGHT, paints.tableHeaderBg)
        canvas.drawText(labels.columnDate, MARGIN_X + 6f, y + 12f, paints.tableHeaderText)
        canvas.drawText(labels.columnMerchant, MARGIN_X + 54f, y + 12f, paints.tableHeaderText)
        canvas.drawText(labels.columnCategorySub, MARGIN_X + 275f, y + 12f, paints.tableHeaderText)
        paints.tableHeaderText.textAlign = Paint.Align.RIGHT
        canvas.drawText(labels.columnAmount, PAGE_WIDTH - MARGIN_X - 6f, y + 12f, paints.tableHeaderText)
        paints.tableHeaderText.textAlign = Paint.Align.LEFT
        y += TABLE_HEADER_HEIGHT

        rows.forEach { row ->
            val merchantWithInstallment = if (row.installmentBadge != null) {
                "${row.merchantLabel} (${row.installmentBadge})"
            } else {
                row.merchantLabel
            }

            canvas.drawText(row.dateLabel, MARGIN_X + 6f, y + 13f, paints.mutedText)
            canvas.drawText(
                truncateText(merchantWithInstallment, paints.bodyText, 212f),
                MARGIN_X + 54f,
                y + 13f,
                paints.bodyText
            )
            canvas.drawText(
                truncateText(row.categoryLabel, paints.mutedText, 160f),
                MARGIN_X + 275f,
                y + 13f,
                paints.mutedText
            )
            paints.bodyText.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                CurrencyFormatter.formatCents(row.amountCents, currency),
                PAGE_WIDTH - MARGIN_X - 6f,
                y + 13f,
                paints.bodyText
            )
            paints.bodyText.textAlign = Paint.Align.LEFT

            canvas.drawLine(MARGIN_X, y + TX_ROW_HEIGHT - 1f, PAGE_WIDTH - MARGIN_X, y + TX_ROW_HEIGHT - 1f, paints.rowDivider)
            y += TX_ROW_HEIGHT
        }
    }

    private fun drawFooter(
        canvas: Canvas,
        generatedAtLabel: String,
        pageNumber: Int,
        totalPages: Int,
        labels: PdfReportLabels,
        paints: PdfPaints
    ) {
        val footerY = PAGE_HEIGHT - 22f
        canvas.drawLine(MARGIN_X, footerY - 12f, PAGE_WIDTH - MARGIN_X, footerY - 12f, paints.rowDivider)
        canvas.drawText("${labels.footerLeftPrefix} $generatedAtLabel", MARGIN_X, footerY, paints.footerText)
        paints.footerText.textAlign = Paint.Align.RIGHT
        canvas.drawText(labels.footerPageFormat.format(Locale.US, pageNumber, totalPages), PAGE_WIDTH - MARGIN_X, footerY, paints.footerText)
        paints.footerText.textAlign = Paint.Align.LEFT
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "..."
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + ellipsis
    }

    private class PdfPaints {
        val headerBg = Paint().apply { color = COLOR_HEADER_BG }
        val limeAccent = Paint().apply { color = COLOR_ACID_LIME }
        val headerBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACID_LIME
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB5BCB3.toInt()
            textSize = 9f
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DARK_TEXT
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BG
            style = Paint.Style.FILL
        }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DIVIDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val cardLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED_TEXT
            textSize = 8.5f
        }
        val cardValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DARK_TEXT
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeaderBg = Paint().apply { color = COLOR_TABLE_HEADER }
        val tableHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED_TEXT
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DARK_TEXT
            textSize = 9.5f
        }
        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED_TEXT
            textSize = 8.8f
        }
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE3E7DF.toInt() }
        val barFill = Paint(Paint.ANTI_ALIAS_FLAG)
        val rowDivider = Paint().apply {
            color = COLOR_DIVIDER
            strokeWidth = 0.7f
        }
        val footerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED_TEXT
            textSize = 8f
        }
    }

    companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        private const val MARGIN_X = 32f
        private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
        private const val HEADER_HEIGHT = 76f
        private const val CONTINUATION_TOP_Y = 64f
        private const val CONTENT_BOTTOM_Y = 804f
        private const val SUMMARY_BLOCK_HEIGHT = 70f
        private const val SECTION_HEADER_HEIGHT = 20f
        private const val TABLE_HEADER_HEIGHT = 18f
        private const val CATEGORY_ROW_HEIGHT = 26f
        private const val TX_ROW_HEIGHT = 18f
        private const val TABLE_MIN_BLOCK_HEIGHT = SECTION_HEADER_HEIGHT + TABLE_HEADER_HEIGHT + TX_ROW_HEIGHT

        private const val COLOR_HEADER_BG = 0xFF0B0C0B.toInt()
        private const val COLOR_ACID_LIME = 0xFFD9FF66.toInt()
        private const val COLOR_CARD_BG = 0xFFF5F7F3.toInt()
        private const val COLOR_TABLE_HEADER = 0xFFEDF0EA.toInt()
        private const val COLOR_DIVIDER = 0xFFDFE4DC.toInt()
        private const val COLOR_DARK_TEXT = 0xFF141613.toInt()
        private const val COLOR_MUTED_TEXT = 0xFF5C635A.toInt()
        private const val COLOR_POSITIVE_DARK = 0xFF2D5E1E.toInt()
        private const val COLOR_OLIVE = 0xFF6B8528.toInt()
        private const val COLOR_WARNING = 0xFFD9951E.toInt()
        private const val COLOR_CRITICAL = 0xFFD93838.toInt()
    }
}
