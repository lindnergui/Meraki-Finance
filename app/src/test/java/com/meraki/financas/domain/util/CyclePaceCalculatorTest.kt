package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CyclePaceCalculatorTest {

    @Test
    fun `calcula inicio meio e fim em ciclo padrao começando no dia 1`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 1),
            billingCycleStartDay = 1,
            zoneId = ZoneOffset.UTC
        )

        val day1 = CyclePaceCalculator.calculate(period, LocalDate.of(2026, 12, 1), ZoneOffset.UTC)
        assertTrue(day1.isCurrentCycle)
        assertEquals(1, day1.daysElapsed)
        assertEquals(31, day1.totalDays)
        assertEquals(31, day1.daysRemaining)
        assertEquals(3, day1.elapsedPercent)

        val mid = CyclePaceCalculator.calculate(period, LocalDate.of(2026, 12, 16), ZoneOffset.UTC)
        assertTrue(mid.isCurrentCycle)
        assertEquals(16, mid.daysElapsed)
        assertEquals(16, mid.daysRemaining)
        assertEquals(52, mid.elapsedPercent)

        val lastDay = CyclePaceCalculator.calculate(period, LocalDate.of(2026, 12, 31), ZoneOffset.UTC)
        assertTrue(lastDay.isCurrentCycle)
        assertEquals(31, lastDay.daysElapsed)
        assertEquals(1, lastDay.daysRemaining)
        assertEquals(100, lastDay.elapsedPercent)
    }

    @Test
    fun `calcula ritmo corretamente em ciclo customizado iniciando no dia 5`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 10),
            billingCycleStartDay = 5,
            zoneId = ZoneOffset.UTC
        )

        val atStart = CyclePaceCalculator.calculate(period, LocalDate.of(2026, 12, 5), ZoneOffset.UTC)
        assertTrue(atStart.isCurrentCycle)
        assertEquals(1, atStart.daysElapsed)
        assertEquals(31, atStart.totalDays)

        val acrossNewYear = CyclePaceCalculator.calculate(period, LocalDate.of(2027, 1, 2), ZoneOffset.UTC)
        assertTrue(acrossNewYear.isCurrentCycle)
        assertEquals(29, acrossNewYear.daysElapsed)
        assertEquals(3, acrossNewYear.daysRemaining)
    }

    @Test
    fun `retorna isCurrentCycle falso fora dos limites do periodo`() {
        val decPeriod = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 1),
            billingCycleStartDay = 1,
            zoneId = ZoneOffset.UTC
        )

        val beforeStart = CyclePaceCalculator.calculate(decPeriod, LocalDate.of(2026, 11, 30), ZoneOffset.UTC)
        assertFalse(beforeStart.isCurrentCycle)
        assertEquals(0, beforeStart.daysElapsed)

        val atEndExclusive = CyclePaceCalculator.calculate(decPeriod, LocalDate.of(2027, 1, 1), ZoneOffset.UTC)
        assertFalse(atEndExclusive.isCurrentCycle)
        assertEquals(0, atEndExclusive.daysRemaining)
    }

    @Test
    fun `evaluateCategoryPace classifica on track, slightly ahead, fast pace e null para metas`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 4, 15),
            billingCycleStartDay = 1,
            zoneId = ZoneOffset.UTC
        )
        // Abril tem 30 dias; dia 15 -> elapsedRatio = 0.50f
        val pace = CyclePaceCalculator.calculate(period, LocalDate.of(2026, 4, 15), ZoneOffset.UTC)
        assertEquals(0.50f, pace.elapsedRatio, 0.001f)

        assertNull(CyclePaceCalculator.evaluateCategoryPace(0.8f, pace, CategoryType.GOAL))
        assertNull(CyclePaceCalculator.evaluateCategoryPace(0f, pace, CategoryType.EXPENSE))

        assertEquals(
            SpendingPaceStatus.ON_TRACK,
            CyclePaceCalculator.evaluateCategoryPace(0.45f, pace, CategoryType.EXPENSE)
        )
        assertEquals(
            SpendingPaceStatus.SLIGHTLY_AHEAD,
            CyclePaceCalculator.evaluateCategoryPace(0.58f, pace, CategoryType.EXPENSE)
        )
        assertEquals(
            SpendingPaceStatus.FAST_PACE,
            CyclePaceCalculator.evaluateCategoryPace(0.70f, pace, CategoryType.EXPENSE)
        )
        assertEquals(
            SpendingPaceStatus.FAST_PACE,
            CyclePaceCalculator.evaluateCategoryPace(1.05f, pace, CategoryType.EXPENSE)
        )

        val pastPace = pace.copy(isCurrentCycle = false)
        assertNull(CyclePaceCalculator.evaluateCategoryPace(0.70f, pastPace, CategoryType.EXPENSE))
    }

    @Test
    fun `computeSuggestedDailyBudgetCents calcula divisao segura ou zero quando sem folga`() {
        assertEquals(15_00L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(150_00L, 10))
        assertEquals(0L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(0L, 10))
        assertEquals(0L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(-5_00L, 10))
        assertEquals(0L, CyclePaceCalculator.computeSuggestedDailyBudgetCents(150_00L, 0))
    }
}
