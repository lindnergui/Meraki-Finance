package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingFormatterTest {

    @Test
    fun `formatGreeting retorna faixa correta para manha, tarde e noite`() {
        assertEquals("Bom dia", GreetingFormatter.formatGreeting(5, ""))
        assertEquals("Bom dia", GreetingFormatter.formatGreeting(11, "   "))
        assertEquals("Boa tarde", GreetingFormatter.formatGreeting(12, ""))
        assertEquals("Boa tarde", GreetingFormatter.formatGreeting(17, ""))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(18, ""))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(23, ""))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(0, ""))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(4, ""))
    }

    @Test
    fun `formatGreeting inclui apenas o primeiro nome quando informado`() {
        assertEquals("Bom dia, Guilherme", GreetingFormatter.formatGreeting(9, "Guilherme"))
        assertEquals("Boa tarde, Ana", GreetingFormatter.formatGreeting(15, "  Ana Paula   Silva  "))
        assertEquals("Boa noite, João", GreetingFormatter.formatGreeting(21, "João"))
    }

    @Test
    fun `extractUserInitials extrai iniciais corretamente com fallback para M`() {
        assertEquals("M", GreetingFormatter.extractUserInitials(""))
        assertEquals("M", GreetingFormatter.extractUserInitials("   "))
        assertEquals("G", GreetingFormatter.extractUserInitials("guilherme"))
        assertEquals("GL", GreetingFormatter.extractUserInitials("Guilherme Lindner"))
        assertEquals("JS", GreetingFormatter.extractUserInitials("  João   Pedro da Silva  "))
    }
}
