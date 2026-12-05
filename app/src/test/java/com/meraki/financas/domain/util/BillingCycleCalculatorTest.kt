package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.BillingCycleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class BillingCycleCalculatorTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun `ciclo padrao dia 1 calcula inicio, fim inclusivo e rangeLabelPtBr`() {
        val period = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 15),
            billingCycleStartDay = 1,
            zoneId = utc
        )

        assertEquals("2026-12", period.cycleKey)
        assertEquals("Dezembro 2026", period.labelPtBr)
        assertEquals(LocalDate.of(2026, 12, 1), period.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), period.endDateInclusive)
        assertEquals("01 dez – 31 dez", period.rangeLabelPtBr)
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
    fun `ciclo customizado dia 10 antes e na data de corte funciona com virada de ano`() {
        val beforeCut = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 9),
            billingCycleStartDay = 10,
            zoneId = utc
        )
        assertEquals("2026-11", beforeCut.cycleKey)
        assertEquals("Novembro 2026", beforeCut.labelPtBr)
        assertEquals("10 nov – 09 dez", beforeCut.rangeLabelPtBr)

        val onCut = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 10),
            billingCycleStartDay = 10,
            zoneId = utc
        )
        assertEquals("2026-12", onCut.cycleKey)
        assertEquals("Dezembro 2026", onCut.labelPtBr)
        assertEquals("10 dez – 09 jan", onCut.rangeLabelPtBr)

        val yearRollover = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 1, 5),
            billingCycleStartDay = 10,
            zoneId = utc
        )
        assertEquals("2025-12", yearRollover.cycleKey)
        assertEquals("10 dez – 09 jan", yearRollover.rangeLabelPtBr)
    }

    @Test
    fun `resolveCycleStartDate calcula corretamente Xo dia util em meses iniciando em sabado, domingo e segunda`() {
        // Agosto 2026 começa no sábado (1=sab, 2=dom): dias úteis 3,4,5,6,7 -> 5º dia útil = 07/08
        assertEquals(
            LocalDate.of(2026, 8, 7),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 8),
                mode = BillingCycleMode.NTH_BUSINESS_DAY,
                businessDay = 5
            )
        )

        // Novembro 2026 começa no domingo (1=dom): dias úteis 2,3,4,5,6 -> 5º dia útil = 06/11
        assertEquals(
            LocalDate.of(2026, 11, 6),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 11),
                mode = BillingCycleMode.NTH_BUSINESS_DAY,
                businessDay = 5
            )
        )

        // Junho 2026 começa na segunda (1=seg): dias úteis 1,2,3,4,5 -> 5º dia útil = 05/06
        assertEquals(
            LocalDate.of(2026, 6, 5),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 6),
                mode = BillingCycleMode.NTH_BUSINESS_DAY,
                businessDay = 5
            )
        )

        // Fevereiro 2026 tem exatamente 20 dias úteis; pedir 20º cai em 27/02 (sexta)
        assertEquals(
            LocalDate.of(2026, 2, 27),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 2),
                mode = BillingCycleMode.NTH_BUSINESS_DAY,
                businessDay = 20
            )
        )
    }

    @Test
    fun `resolveCycleStartDate calcula corretamente ultimo dia util de meses encerrando no fim de semana e dia util`() {
        // Maio 2026 termina no domingo (31=dom, 30=sab) -> último dia útil = sexta 29/05
        assertEquals(
            LocalDate.of(2026, 5, 29),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 5),
                mode = BillingCycleMode.LAST_BUSINESS_DAY
            )
        )

        // Outubro 2026 termina no sábado (31=sab) -> último dia útil = sexta 30/10
        assertEquals(
            LocalDate.of(2026, 10, 30),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 10),
                mode = BillingCycleMode.LAST_BUSINESS_DAY
            )
        )

        // Dezembro 2026 termina na quinta (31=qui) -> último dia útil = 31/12
        assertEquals(
            LocalDate.of(2026, 12, 31),
            BillingCycleCalculator.resolveCycleStartDate(
                yearMonth = YearMonth.of(2026, 12),
                mode = BillingCycleMode.LAST_BUSINESS_DAY
            )
        )
    }

    @Test
    fun `calculo completo com NTH_BUSINESS_DAY e daysUntilNextCycle funciona com precisao`() {
        // Dezembro 2026: 1=ter, 5º dia útil = 07/12/2026
        // Janeiro 2027: 1=sex, 2=sab, 3=dom, 4=seg, 5=ter, 6=qua, 7=qui -> 5º dia útil = 07/01/2027
        // Novembro 2026: 5º dia útil = 06/11/2026
        val beforeFifthBusinessDay = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 6),
            billingCycleStartDay = 1,
            zoneId = utc,
            mode = BillingCycleMode.NTH_BUSINESS_DAY,
            businessDay = 5
        )
        assertEquals("2026-11", beforeFifthBusinessDay.cycleKey)
        assertEquals(LocalDate.of(2026, 11, 6), beforeFifthBusinessDay.startDate)
        assertEquals(LocalDate.of(2026, 12, 6), beforeFifthBusinessDay.endDateInclusive)
        assertEquals("06 nov – 06 dez", beforeFifthBusinessDay.rangeLabelPtBr)

        val paceLastDay = CyclePaceCalculator.calculate(
            period = beforeFifthBusinessDay,
            today = LocalDate.of(2026, 12, 6),
            zoneId = utc
        )
        assertTrue(paceLastDay.isCurrentCycle)
        assertEquals(1, paceLastDay.daysUntilNextCycle)

        val onFifthBusinessDay = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 7),
            billingCycleStartDay = 1,
            zoneId = utc,
            mode = BillingCycleMode.NTH_BUSINESS_DAY,
            businessDay = 5
        )
        assertEquals("2026-12", onFifthBusinessDay.cycleKey)
        assertEquals(LocalDate.of(2026, 12, 7), onFifthBusinessDay.startDate)
        assertEquals(LocalDate.of(2027, 1, 6), onFifthBusinessDay.endDateInclusive)
        assertEquals("07 dez – 06 jan", onFifthBusinessDay.rangeLabelPtBr)

        val paceStartDay = CyclePaceCalculator.calculate(
            period = onFifthBusinessDay,
            today = LocalDate.of(2026, 12, 7),
            zoneId = utc
        )
        assertEquals(31, paceStartDay.daysUntilNextCycle)

        val outOfCyclePace = CyclePaceCalculator.calculate(
            period = onFifthBusinessDay,
            today = LocalDate.of(2026, 12, 6),
            zoneId = utc
        )
        assertFalse(outOfCyclePace.isCurrentCycle)
        assertEquals(0, outOfCyclePace.daysUntilNextCycle)
    }

    @Test
    fun `calculateForOffset nunca pula nem duplica meses em modo dia util`() {
        val today = LocalDate.of(2026, 12, 6) // ainda no ciclo 2026-11 (06 nov - 06 dez)
        val current = BillingCycleCalculator.calculateForOffset(
            today = today,
            monthOffset = 0,
            mode = BillingCycleMode.NTH_BUSINESS_DAY,
            fixedDay = 1,
            businessDay = 5,
            zoneId = utc
        )
        val previous = BillingCycleCalculator.calculateForOffset(
            today = today,
            monthOffset = -1,
            mode = BillingCycleMode.NTH_BUSINESS_DAY,
            fixedDay = 1,
            businessDay = 5,
            zoneId = utc
        )
        val next = BillingCycleCalculator.calculateForOffset(
            today = today,
            monthOffset = 1,
            mode = BillingCycleMode.NTH_BUSINESS_DAY,
            fixedDay = 1,
            businessDay = 5,
            zoneId = utc
        )

        assertEquals("2026-11", current.cycleKey)
        assertEquals("2026-10", previous.cycleKey)
        assertEquals("2026-12", next.cycleKey)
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

    @Test
    fun `calculate e formatCycleRuleSummary produzem rotulos corretos em Ingles e Portugues`() {
        val enPeriod = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 15),
            billingCycleStartDay = 10,
            zoneId = utc,
            locale = Locale.ENGLISH
        )
        assertEquals("December 2026", enPeriod.label)
        assertEquals("Dec 10 – Jan 09", enPeriod.rangeLabel)

        val ptPeriod = BillingCycleCalculator.calculate(
            referenceDate = LocalDate.of(2026, 12, 15),
            billingCycleStartDay = 10,
            zoneId = utc,
            locale = Locale.forLanguageTag("pt-BR")
        )
        assertEquals("Dezembro 2026", ptPeriod.label)
        assertEquals("10 dez – 09 jan", ptPeriod.rangeLabel)

        assertEquals(
            "Day 15",
            BillingCycleCalculator.formatCycleRuleSummary(
                mode = BillingCycleMode.FIXED_DAY,
                fixedDay = 15,
                businessDay = 5,
                locale = Locale.ENGLISH
            )
        )
        assertEquals(
            "Last business day",
            BillingCycleCalculator.formatCycleRuleSummary(
                mode = BillingCycleMode.LAST_BUSINESS_DAY,
                fixedDay = 1,
                businessDay = 5,
                locale = Locale.ENGLISH
            )
        )

        val expectedOrdinals = mapOf(
            1 to "1st business day",
            2 to "2nd business day",
            3 to "3rd business day",
            5 to "5th business day",
            11 to "11th business day",
            12 to "12th business day",
            13 to "13th business day",
            20 to "20th business day"
        )
        expectedOrdinals.forEach { (day, expected) ->
            assertEquals(
                expected,
                BillingCycleCalculator.formatCycleRuleSummary(
                    mode = BillingCycleMode.NTH_BUSINESS_DAY,
                    fixedDay = 1,
                    businessDay = day,
                    locale = Locale.ENGLISH
                )
            )
        }

        val ptBr = Locale.forLanguageTag("pt-BR")
        assertEquals(
            "Dia 15",
            BillingCycleCalculator.formatCycleRuleSummary(BillingCycleMode.FIXED_DAY, 15, 5, ptBr)
        )
        assertEquals(
            "5º dia útil",
            BillingCycleCalculator.formatCycleRuleSummary(BillingCycleMode.NTH_BUSINESS_DAY, 1, 5, ptBr)
        )
        assertEquals(
            "Último dia útil",
            BillingCycleCalculator.formatCycleRuleSummary(BillingCycleMode.LAST_BUSINESS_DAY, 1, 5, ptBr)
        )
    }
}
