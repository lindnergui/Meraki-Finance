package com.meraki.financas.data.report

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.SubcategorySpendItem
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.util.BillingCycleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class MonthlyPdfReportDataBuilderTest {

    @Test
    fun `constroi dados do relatorio ordenando lancamentos mais recentes primeiro e formatando parcelas`() {
        val cat1 = CategoryEntity(1L, "Custos Fixos", 40, CategoryType.EXPENSE, "home", 0)
        val cat2 = CategoryEntity(2L, "Conforto", 60, CategoryType.EXPENSE, "weekend", 1)
        val sub1 = SubcategoryEntity(10L, 1L, "Moradia", 0)
        val sub2 = SubcategoryEntity(20L, 2L, "Restaurantes", 0)

        val categoriesWithSubs = listOf(
            CategoryWithSubcategories(cat1, listOf(sub1)),
            CategoryWithSubcategories(cat2, listOf(sub2))
        )

        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 1),
            billingCycleStartDay = 1,
            zoneId = ZoneOffset.UTC
        )
        val overview = MonthlyBudgetOverview(
            period = period,
            totalIncomeCents = 500_000L,
            totalSpentCents = 150_000L,
            remainingCents = 350_000L,
            overallUsagePercent = 30.0,
            categories = listOf(
                CategoryBudgetSummary(cat1, 200_000L, 120_000L, 80_000L, 0.6f, 60.0, BudgetAlertLevel.NORMAL),
                CategoryBudgetSummary(cat2, 300_000L, 30_000L, 270_000L, 0.1f, 10.0, BudgetAlertLevel.NORMAL)
            ),
            pendingCount = 0
        )

        val olderMillis = LocalDateTime.of(2026, 12, 3, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val newerMillis = LocalDateTime.of(2026, 12, 18, 19, 45).toInstant(ZoneOffset.UTC).toEpochMilli()

        val txs = listOf(
            TransactionEntity(
                id = 1L,
                amountCents = 120_000L,
                merchantName = "Aluguel",
                categoryId = 1L,
                subcategoryId = 10L,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.MANUAL,
                timestamp = olderMillis
            ),
            TransactionEntity(
                id = 2L,
                amountCents = 30_000L,
                merchantName = "Bistrô",
                categoryId = 2L,
                subcategoryId = 20L,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.NOTIFICATION,
                timestamp = newerMillis,
                installmentGroupId = "inst-1",
                installmentNumber = 2,
                installmentTotal = 6
            )
        )

        val topSubs = (1..7).map { idx ->
            SubcategorySpendItem(
                subcategoryId = idx.toLong(),
                subcategoryName = "Sub $idx",
                categoryName = "Custos Fixos",
                categoryIconKey = "home",
                spentCents = (1000L * (10 - idx)),
                sharePercent = 10.0
            )
        }

        val report = MonthlyPdfReportDataBuilder.build(
            userName = " Guilherme ",
            overview = overview,
            categoriesWithSubcategories = categoriesWithSubs,
            transactions = txs,
            topSubcategories = topSubs,
            generatedAt = LocalDateTime.of(2026, 12, 20, 14, 30),
            zoneId = ZoneOffset.UTC
        )

        assertEquals("Guilherme", report.userName)
        assertEquals("2026-12", report.cycleKey)
        assertEquals("20/12/2026 às 14:30", report.generatedAtLabel)
        assertEquals(5, report.topSubcategories.size)

        assertEquals(2, report.transactions.size)
        assertEquals("Bistrô", report.transactions[0].merchantLabel)
        assertEquals("18/12", report.transactions[0].dateLabel)
        assertEquals("2/6", report.transactions[0].installmentBadge)
        assertEquals("Conforto / Restaurantes", report.transactions[0].categoryLabel)

        assertEquals("Aluguel", report.transactions[1].merchantLabel)
        assertNull(report.transactions[1].installmentBadge)
    }

    @Test
    fun `paginateTransactions divide paginas corretamente para lista vazia, pagina unica e multi-pagina`() {
        assertTrue(MonthlyPdfReportDataBuilder.paginateTransactions(0, 10, 35).isEmpty())

        assertEquals(
            listOf(0 until 8),
            MonthlyPdfReportDataBuilder.paginateTransactions(8, 10, 35)
        )

        assertEquals(
            listOf(0 until 10, 10 until 45, 45 until 52),
            MonthlyPdfReportDataBuilder.paginateTransactions(52, 10, 35)
        )

        assertEquals(
            listOf(0 until 25, 25 until 30),
            MonthlyPdfReportDataBuilder.paginateTransactions(30, 0, 25)
        )
    }
}
