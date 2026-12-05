package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class InstallmentCalculatorTest {

    @Test
    fun `modo TOTAL_AMOUNT divide valor com resto exato na primeira parcela`() {
        val startMillis = LocalDateTime.of(2026, 1, 15, 10, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

        val plan = InstallmentCalculator.generatePlan(
            baseAmountCents = 100_00L,
            totalInstallments = 3,
            mode = InstallmentAmountMode.TOTAL_AMOUNT,
            firstTimestampMillis = startMillis,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(3, plan.size)
        assertEquals(listOf(33_34L, 33_33L, 33_33L), plan.map { it.amountCents })
        assertEquals(100_00L, plan.sumOf { it.amountCents })
        assertEquals(listOf(1, 2, 3), plan.map { it.installmentNumber })
        assertEquals(listOf(3, 3, 3), plan.map { it.totalInstallments })
    }

    @Test
    fun `modo PER_INSTALLMENT multiplica valor fixo por parcela`() {
        val startMillis = LocalDateTime.of(2026, 3, 10, 12, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

        val plan = InstallmentCalculator.generatePlan(
            baseAmountCents = 50_00L,
            totalInstallments = 6,
            mode = InstallmentAmountMode.PER_INSTALLMENT,
            firstTimestampMillis = startMillis,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(6, plan.size)
        assertEquals(List(6) { 50_00L }, plan.map { it.amountCents })
        assertEquals(300_00L, InstallmentCalculator.calculateTotalCents(50_00L, 6, InstallmentAmountMode.PER_INSTALLMENT))
    }

    @Test
    fun `projeta datas mensais ajustando fim de mes em fevereiro comum e bissexto`() {
        val nonLeapStart = LocalDateTime.of(2025, 1, 31, 9, 30)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        val nonLeapPlan = InstallmentCalculator.generatePlan(
            baseAmountCents = 300_00L,
            totalInstallments = 3,
            mode = InstallmentAmountMode.TOTAL_AMOUNT,
            firstTimestampMillis = nonLeapStart,
            zoneId = ZoneOffset.UTC
        )

        val nonLeapDates = nonLeapPlan.map {
            Instant.ofEpochMilli(it.timestamp).atZone(ZoneOffset.UTC).toLocalDate().toString()
        }
        assertEquals(listOf("2025-01-31", "2025-02-28", "2025-03-31"), nonLeapDates)

        val leapStart = LocalDateTime.of(2024, 1, 31, 9, 30)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        val leapPlan = InstallmentCalculator.generatePlan(
            baseAmountCents = 200_00L,
            totalInstallments = 2,
            mode = InstallmentAmountMode.TOTAL_AMOUNT,
            firstTimestampMillis = leapStart,
            zoneId = ZoneOffset.UTC
        )

        val leapDates = leapPlan.map {
            Instant.ofEpochMilli(it.timestamp).atZone(ZoneOffset.UTC).toLocalDate().toString()
        }
        assertEquals(listOf("2024-01-31", "2024-02-29"), leapDates)
    }

    @Test
    fun `rejeita valor zerado ou quantidade de parcelas fora do limite`() {
        val now = 1_797_000_000_000L
        assertThrows(IllegalArgumentException::class.java) {
            InstallmentCalculator.generatePlan(0L, 3, InstallmentAmountMode.TOTAL_AMOUNT, now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            InstallmentCalculator.generatePlan(100_00L, 0, InstallmentAmountMode.TOTAL_AMOUNT, now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            InstallmentCalculator.generatePlan(
                100_00L,
                InstallmentCalculator.MAX_INSTALLMENTS + 1,
                InstallmentAmountMode.TOTAL_AMOUNT,
                now
            )
        }
    }
}
