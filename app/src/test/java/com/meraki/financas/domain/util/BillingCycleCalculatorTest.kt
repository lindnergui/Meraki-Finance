package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BillingCycleCalculatorTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun `ciclo padrao dia 1 calcula inicio e fim exatos do mes`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 15),
            billingCycleStartDay = 1,
            zoneId = utc
        )

        assertEquals("2026-12", period.cycleKey)
        assertEquals("Dezembro 2026", period.labelPtBr)
        assertEquals(
            LocalDate.of(2026, 12, 1).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.startMillis
        )
        assertEquals(
            LocalDate.of(2027, 1, 1).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.endMillis
        )
    }

    @Test
    fun `ciclo customizado dia 10 antes da data de corte retorna mes anterior`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 9),
            billingCycleStartDay = 10,
            zoneId = utc
        )

        assertEquals("2026-11", period.cycleKey)
        assertEquals("Novembro 2026", period.labelPtBr)
        assertEquals(
            LocalDate.of(2026, 11, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.startMillis
        )
        assertEquals(
            LocalDate.of(2026, 12, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.endMillis
        )
    }

    @Test
    fun `ciclo customizado dia 10 na data de corte inicia novo ciclo`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 10),
            billingCycleStartDay = 10,
            zoneId = utc
        )

        assertEquals("2026-12", period.cycleKey)
        assertEquals("Dezembro 2026", period.labelPtBr)
        assertEquals(
            LocalDate.of(2026, 12, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.startMillis
        )
        assertEquals(
            LocalDate.of(2027, 1, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.endMillis
        )
    }

    @Test
    fun `ciclo customizado trata corretamente virada de ano`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 1, 5),
            billingCycleStartDay = 10,
            zoneId = utc
        )

        assertEquals("2025-12", period.cycleKey)
        assertEquals("Dezembro 2025", period.labelPtBr)
        assertEquals(
            LocalDate.of(2025, 12, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.startMillis
        )
        assertEquals(
            LocalDate.of(2026, 1, 10).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.endMillis
        )
    }

    @Test
    fun `dia inicial fora do intervalo 1 a 28 sofre clamp seguro`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 2, 28),
            billingCycleStartDay = 31,
            zoneId = utc
        )

        assertEquals("2026-02", period.cycleKey)
        assertEquals("Fevereiro 2026", period.labelPtBr)
        assertEquals(
            LocalDate.of(2026, 2, 28).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.startMillis
        )
        assertEquals(
            LocalDate.of(2026, 3, 28).atStartOfDay(utc).toInstant().toEpochMilli(),
            period.endMillis
        )
    }
}
