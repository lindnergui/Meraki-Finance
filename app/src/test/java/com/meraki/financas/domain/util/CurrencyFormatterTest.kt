package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun `formatCents formata zero corretamente`() {
        assertEquals("R$ 0,00", CurrencyFormatter.formatCents(0L))
    }

    @Test
    fun `formatCents formata centavos e milhares no padrao pt-BR`() {
        assertEquals("R$ 180,45", CurrencyFormatter.formatCents(18045L))
        assertEquals("R$ 2.005,00", CurrencyFormatter.formatCents(200500L))
    }

    @Test
    fun `formatCents formata valores negativos corretamente`() {
        assertEquals("-R$ 180,45", CurrencyFormatter.formatCents(-18045L))
    }

    @Test
    fun `formatCurrency e reaisToCents evitam erro de ponto flutuante`() {
        assertEquals(18045L, CurrencyFormatter.reaisToCents(180.45))
        assertEquals("R$ 180,45", CurrencyFormatter.formatCurrency(180.45))
        assertEquals("R$ 2.005,00", CurrencyFormatter.formatCurrency(2005.0))
    }

    @Test
    fun `formatPercentage e formatRatioAsPercentage formatam com virgula`() {
        assertEquals("91,4%", CurrencyFormatter.formatPercentage(91.4))
        assertEquals("100,0%", CurrencyFormatter.formatPercentage(100.0))
        assertEquals("80%", CurrencyFormatter.formatPercentage(80.0, decimals = 0))
        assertEquals("86,0%", CurrencyFormatter.formatRatioAsPercentage(0.86f))
    }

    @Test
    fun `formatOrMask e formatSignedOrMask respeitam Modo Privacidade`() {
        assertEquals("R$ 2.005,00", CurrencyFormatter.formatOrMask(200_500L, hideValues = false))
        assertEquals("R$ •••••", CurrencyFormatter.formatOrMask(200_500L, hideValues = true))
        assertEquals("R$ •••••", CurrencyFormatter.formatOrMask(-18045L, hideValues = true))

        assertEquals("+R$ 150,00", CurrencyFormatter.formatSignedOrMask(15_000L, hideValues = false))
        assertEquals("R$ 0,00", CurrencyFormatter.formatSignedOrMask(0L, hideValues = false))
        assertEquals("-R$ 50,00", CurrencyFormatter.formatSignedOrMask(-5_000L, hideValues = false))
        assertEquals("R$ •••••", CurrencyFormatter.formatSignedOrMask(15_000L, hideValues = true))
    }
}
