package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class SearchTransactionsUseCaseTest {

    private val categories = listOf(
        CategoryWithSubcategories(
            category = CategoryEntity(1L, "Custos Fixos", 50, CategoryType.EXPENSE, "home", 0),
            subcategories = listOf(SubcategoryEntity(10L, 1L, "Transporte", 0))
        ),
        CategoryWithSubcategories(
            category = CategoryEntity(2L, "Conforto", 50, CategoryType.EXPENSE, "weekend", 1),
            subcategories = listOf(SubcategoryEntity(20L, 2L, "Padaria e Café", 0))
        )
    )

    private val today = LocalDate.of(2026, 12, 5)

    private fun millisOn(date: LocalDate, hour: Int): Long =
        date.atTime(hour, 30).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val sampleTransactions = listOf(
        TransactionEntity(
            id = 1L,
            amountCents = 4_290L,
            merchantName = "Padaria São João",
            categoryId = 2L,
            subcategoryId = 20L,
            status = TransactionStatus.CONFIRMED,
            origin = TransactionOrigin.NOTIFICATION,
            timestamp = millisOn(today, 9),
            notes = "Café da manhã"
        ),
        TransactionEntity(
            id = 2L,
            amountCents = 12_000L,
            merchantName = "Uber Viagem",
            categoryId = 1L,
            subcategoryId = 10L,
            status = TransactionStatus.CONFIRMED,
            origin = TransactionOrigin.MANUAL,
            timestamp = millisOn(today.minusDays(1), 18),
            notes = "Aeroporto"
        ),
        TransactionEntity(
            id = 3L,
            amountCents = 50_000L,
            merchantName = "Aluguel Dezembro",
            categoryId = 1L,
            subcategoryId = null,
            status = TransactionStatus.CONFIRMED,
            origin = TransactionOrigin.MANUAL,
            timestamp = millisOn(today.minusDays(45), 10)
        )
    )

    @Test
    fun `busca sem acento encontra estabelecimento, categoria e notas`() {
        val result = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                query = "sao joao",
                period = TransactionPeriodFilter.ALL
            ),
            today = today,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(1, result.totalCount)
        assertEquals("Padaria São João", result.items.first().transaction.merchantName)
        assertEquals(4_290L, result.totalAmountCents)
    }

    @Test
    fun `combina filtros de periodo, categoria, origem e agrupa datas corretamente`() {
        val cycleResult = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                period = TransactionPeriodFilter.CURRENT_CYCLE
            ),
            today = today,
            zoneId = ZoneOffset.UTC,
            locale = Locale.forLanguageTag("pt-BR")
        )

        assertEquals(2, cycleResult.totalCount)
        assertEquals(16_290L, cycleResult.totalAmountCents)
        assertEquals(2, cycleResult.dateGroups.size)
        assertEquals("Hoje · 05 dez", cycleResult.dateGroups[0].headerLabel)
        assertEquals("Ontem · 04 dez", cycleResult.dateGroups[1].headerLabel)

        val enCycleResult = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                period = TransactionPeriodFilter.CURRENT_CYCLE
            ),
            today = today,
            zoneId = ZoneOffset.UTC,
            locale = Locale.ENGLISH
        )
        assertEquals("Today · Dec 05", enCycleResult.dateGroups[0].headerLabel)
        assertEquals("Yesterday · Dec 04", enCycleResult.dateGroups[1].headerLabel)

        val notificationOnly = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                period = TransactionPeriodFilter.ALL,
                categoryId = 2L,
                origin = TransactionOriginFilter.NOTIFICATION
            ),
            today = today,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(1, notificationOnly.totalCount)
        assertEquals(1L, notificationOnly.items.first().transaction.id)
    }

    @Test
    fun `ordena corretamente por maior valor e menor valor`() {
        val highestFirst = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                period = TransactionPeriodFilter.ALL,
                sortOrder = TransactionSortOrder.HIGHEST_AMOUNT
            ),
            today = today,
            zoneId = ZoneOffset.UTC
        )
        assertEquals(listOf(3L, 2L, 1L), highestFirst.items.map { it.transaction.id })

        val lowestFirst = SearchTransactionsUseCase.filterAndGroup(
            transactions = sampleTransactions,
            categoriesWithSubcategories = categories,
            billingCycleStartDay = 1,
            filter = TransactionSearchFilter(
                period = TransactionPeriodFilter.ALL,
                sortOrder = TransactionSortOrder.LOWEST_AMOUNT
            ),
            today = today,
            zoneId = ZoneOffset.UTC
        )
        assertEquals(listOf(1L, 2L, 3L), lowestFirst.items.map { it.transaction.id })
    }
}
