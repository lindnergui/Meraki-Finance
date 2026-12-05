package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.SupportedCurrency
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun `formatCents e alias format formatam BRL, USD, EUR e GBP com centavos, milhares e negativos`() {
        assertEquals("R$ 0,00", CurrencyFormatter.formatCents(0L, SupportedCurrency.BRL))
        assertEquals("$ 0.00", CurrencyFormatter.formatCents(0L, SupportedCurrency.USD))
        assertEquals("€ 0,00", CurrencyFormatter.formatCents(0L, SupportedCurrency.EUR))
        assertEquals("£ 0.00", CurrencyFormatter.formatCents(0L, SupportedCurrency.GBP))

        assertEquals("R$ 180,45", CurrencyFormatter.formatCents(18045L))
        assertEquals("R$ 1.250,00", CurrencyFormatter.format(125_000L, SupportedCurrency.BRL))
        assertEquals("$ 1,250.00", CurrencyFormatter.format(125_000L, SupportedCurrency.USD))
        assertEquals("€ 1.250,00", CurrencyFormatter.format(125_000L, SupportedCurrency.EUR))
        assertEquals("£ 1,250.00", CurrencyFormatter.format(125_000L, SupportedCurrency.GBP))

        assertEquals("R$ 12.345.678,90", CurrencyFormatter.formatCents(1_234_567_890L, SupportedCurrency.BRL))
        assertEquals("$ 12,345,678.90", CurrencyFormatter.formatCents(1_234_567_890L, SupportedCurrency.USD))

        assertEquals("-R$ 180,45", CurrencyFormatter.formatCents(-18045L, SupportedCurrency.BRL))
        assertEquals("-$ 180.45", CurrencyFormatter.formatCents(-18045L, SupportedCurrency.USD))
        assertEquals("-€ 180,45", CurrencyFormatter.formatCents(-18045L, SupportedCurrency.EUR))
        assertEquals("-£ 180.45", CurrencyFormatter.formatCents(-18045L, SupportedCurrency.GBP))
    }

    @Test
    fun `formatCurrency e reaisToCents evitam erro de ponto flutuante`() {
        assertEquals(18045L, CurrencyFormatter.reaisToCents(180.45))
        assertEquals("R$ 180,45", CurrencyFormatter.formatCurrency(180.45))
        assertEquals("$ 2,005.00", CurrencyFormatter.formatCurrency(2005.0, SupportedCurrency.USD))
    }

    @Test
    fun `formatPercentage e formatRatioAsPercentage formatam com virgula`() {
        assertEquals("91,4%", CurrencyFormatter.formatPercentage(91.4))
        assertEquals("100,0%", CurrencyFormatter.formatPercentage(100.0))
        assertEquals("80%", CurrencyFormatter.formatPercentage(80.0, decimals = 0))
        assertEquals("86,0%", CurrencyFormatter.formatRatioAsPercentage(0.86f))
    }

    @Test
    fun `formatOrMask, formatSignedOrMask e maskedCurrency respeitam simbolo da moeda ativa`() {
        assertEquals("R$ •••••", CurrencyFormatter.maskedCurrency(SupportedCurrency.BRL))
        assertEquals("$ •••••", CurrencyFormatter.maskedCurrency(SupportedCurrency.USD))
        assertEquals("€ •••••", CurrencyFormatter.maskedCurrency(SupportedCurrency.EUR))
        assertEquals("£ •••••", CurrencyFormatter.maskedCurrency(SupportedCurrency.GBP))

        assertEquals("R$ 2.005,00", CurrencyFormatter.formatOrMask(200_500L, hideValues = false))
        assertEquals("R$ •••••", CurrencyFormatter.formatOrMask(200_500L, hideValues = true))
        assertEquals("$ •••••", CurrencyFormatter.formatOrMask(200_500L, hideValues = true, SupportedCurrency.USD))
        assertEquals("€ 42,90", CurrencyFormatter.formatOrMask(4_290L, hideValues = false, SupportedCurrency.EUR))
        assertEquals("£ •••••", CurrencyFormatter.formatOrMask(-1_240L, hideValues = true, SupportedCurrency.GBP))

        assertEquals("+R$ 150,00", CurrencyFormatter.formatSignedOrMask(15_000L, hideValues = false))
        assertEquals("+$ 150.00", CurrencyFormatter.formatSignedOrMask(15_000L, hideValues = false, SupportedCurrency.USD))
        assertEquals("£ 0.00", CurrencyFormatter.formatSignedOrMask(0L, hideValues = false, SupportedCurrency.GBP))
        assertEquals("-€ 50,00", CurrencyFormatter.formatSignedOrMask(-5_000L, hideValues = false, SupportedCurrency.EUR))
        assertEquals("€ •••••", CurrencyFormatter.formatSignedOrMask(15_000L, hideValues = true, SupportedCurrency.EUR))
    }

    @Test
    fun `SupportedCurrency fromCode faz match case-insensitive com fallback seguro para BRL`() {
        assertEquals(SupportedCurrency.BRL, SupportedCurrency.fromCode(null))
        assertEquals(SupportedCurrency.BRL, SupportedCurrency.fromCode(""))
        assertEquals(SupportedCurrency.BRL, SupportedCurrency.fromCode("JPY"))
        assertEquals(SupportedCurrency.USD, SupportedCurrency.fromCode(" usd "))
        assertEquals(SupportedCurrency.EUR, SupportedCurrency.fromCode("EUR"))
        assertEquals(SupportedCurrency.GBP, SupportedCurrency.fromCode("gbp"))
    }
}
