package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetRebalancerTest {

    @Test
    fun `rebalanceAfterAdd fecha exatamente 100 por cento sem valores negativos`() {
        val existing = mapOf(
            1L to 9,
            2L to 9,
            3L to 32,
            4L to 50
        )

        val result = BudgetRebalancer.rebalanceAfterAdd(
            existing = existing,
            newCategoryId = 5L,
            desiredNewPercent = 10
        )

        assertEquals(5, result.size)
        assertEquals(10, result[5L])
        assertEquals(100, result.values.sum())
        assertTrue(result.values.all { it in 0..100 })
    }

    @Test
    fun `rebalanceAfterAdd funciona quando existentes somavam zero ou estavam vazios`() {
        val singleResult = BudgetRebalancer.rebalanceAfterAdd(
            existing = emptyMap(),
            newCategoryId = 1L,
            desiredNewPercent = 25
        )
        assertEquals(mapOf(1L to 100), singleResult)

        val zeroExisting = BudgetRebalancer.rebalanceAfterAdd(
            existing = mapOf(1L to 0, 2L to 0),
            newCategoryId = 3L,
            desiredNewPercent = 40
        )
        assertEquals(100, zeroExisting.values.sum())
        assertEquals(40, zeroExisting[3L])
        assertTrue(zeroExisting.values.all { it >= 0 })
    }

    @Test
    fun `rebalanceAfterDelete transfere percentual para categoria destino quando informada`() {
        val existing = mapOf(
            1L to 15,
            2L to 25,
            3L to 60
        )

        val result = BudgetRebalancer.rebalanceAfterDelete(
            existing = existing,
            deletedCategoryId = 1L,
            absorbIntoCategoryId = 2L
        )

        assertEquals(mapOf(2L to 40, 3L to 60), result)
        assertEquals(100, result.values.sum())
    }

    @Test
    fun `rebalanceAfterDelete redistribui proporcionalmente quando nao ha categoria destino`() {
        val existing = mapOf(
            1L to 10,
            2L to 30,
            3L to 60
        )

        val result = BudgetRebalancer.rebalanceAfterDelete(
            existing = existing,
            deletedCategoryId = 1L,
            absorbIntoCategoryId = null
        )

        assertEquals(2, result.size)
        assertEquals(100, result.values.sum())
        assertEquals(33, result[2L])
        assertEquals(67, result[3L])
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rebalanceAfterDelete falha se tentar remover a ultima categoria`() {
        BudgetRebalancer.rebalanceAfterDelete(
            existing = mapOf(1L to 100),
            deletedCategoryId = 1L
        )
    }
}
