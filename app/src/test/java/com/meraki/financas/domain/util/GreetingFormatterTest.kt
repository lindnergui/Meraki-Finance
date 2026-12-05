package com.meraki.financas.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class GreetingFormatterTest {

    @Test
    fun `formatGreeting retorna faixa correta para manha, tarde e noite`() {
        val ptBr = Locale.forLanguageTag("pt-BR")
        assertEquals("Bom dia", GreetingFormatter.formatGreeting(5, "", locale = ptBr))
        assertEquals("Bom dia", GreetingFormatter.formatGreeting(11, "   ", locale = ptBr))
        assertEquals("Boa tarde", GreetingFormatter.formatGreeting(12, "", locale = ptBr))
        assertEquals("Boa tarde", GreetingFormatter.formatGreeting(17, "", locale = ptBr))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(18, "", locale = ptBr))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(23, "", locale = ptBr))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(0, "", locale = ptBr))
        assertEquals("Boa noite", GreetingFormatter.formatGreeting(4, "", locale = ptBr))
    }

    @Test
    fun `formatGreeting inclui apenas o primeiro nome quando informado`() {
        val ptBr = Locale.forLanguageTag("pt-BR")
        assertEquals("Bom dia, Guilherme", GreetingFormatter.formatGreeting(9, "Guilherme", locale = ptBr))
        assertEquals("Boa tarde, Ana", GreetingFormatter.formatGreeting(15, "  Ana Paula   Silva  ", locale = ptBr))
        assertEquals("Boa noite, João", GreetingFormatter.formatGreeting(21, "João", locale = ptBr))
    }

    @Test
    fun `formatGreeting formats English greetings when locale is English`() {
        assertEquals("Good morning", GreetingFormatter.formatGreeting(8, "", locale = Locale.ENGLISH))
        assertEquals("Good afternoon", GreetingFormatter.formatGreeting(14, "   ", locale = Locale.US))
        assertEquals("Good evening", GreetingFormatter.formatGreeting(20, "", locale = Locale.ENGLISH))
        assertEquals(
            "Good morning, Alice",
            GreetingFormatter.formatGreeting(9, "  Alice   Smith ", locale = Locale.ENGLISH)
        )
        assertEquals(
            "Good evening, Bob",
            GreetingFormatter.formatGreeting(22, "Bob", locale = Locale.US)
        )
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
