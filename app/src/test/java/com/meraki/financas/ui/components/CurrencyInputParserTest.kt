package com.meraki.financas.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyInputParserTest {

    @Test
    fun `retorna zero para entradas vazias, apenas zeros ou sem digitos`() {
        assertEquals(0L, parseDigitsToCents(""))
        assertEquals(0L, parseDigitsToCents("0"))
        assertEquals(0L, parseDigitsToCents("0000"))
        assertEquals(0L, parseDigitsToCents("R$ ,"))
    }

    @Test
    fun `ignora zeros a esquerda e preserva centavos`() {
        assertEquals(5L, parseDigitsToCents("005"))
        assertEquals(45L, parseDigitsToCents("45"))
        assertEquals(18045L, parseDigitsToCents("18045"))
        assertEquals(18045L, parseDigitsToCents("00018045"))
    }

    @Test
    fun `extrai digitos de texto ja formatado com milhares e virgula`() {
        assertEquals(200500L, parseDigitsToCents("R$ 2.005,00"))
        assertEquals(123456789L, parseDigitsToCents("R$ 1.234.567,89"))
    }

    @Test
    fun `protege contra overflow respeitando MAX_CURRENCY_CENTS`() {
        assertEquals(MAX_CURRENCY_CENTS, parseDigitsToCents("99999999999"))
        assertEquals(MAX_CURRENCY_CENTS, parseDigitsToCents("100000000000"))
        assertEquals(MAX_CURRENCY_CENTS, parseDigitsToCents("99999999999999999999999"))
    }
}
