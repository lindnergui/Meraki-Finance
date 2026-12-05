package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.AppLanguage
import java.util.Locale

/**
 * Formata saudações dinâmicas e iniciais de perfil do usuário para a interface local.
 */
object GreetingFormatter {

    private val whitespaceRegex = Regex("\\s+")

    /**
     * Retorna `"Bom dia"`, `"Boa tarde"` ou `"Boa noite"` em PT-BR (ou equivalente em inglês),
     * adicionando `", PrimeiroNome"` quando [userName] não está em branco.
     */
    fun formatGreeting(
        hourOfDay: Int,
        userName: String,
        locale: Locale = Locale.getDefault()
    ): String {
        val safeHour = ((hourOfDay % 24) + 24) % 24
        val isPt = AppLanguage.isPortuguese(locale)
        val prefix = if (isPt) {
            when (safeHour) {
                in 5..11 -> "Bom dia"
                in 12..17 -> "Boa tarde"
                else -> "Boa noite"
            }
        } else {
            when (safeHour) {
                in 5..11 -> "Good morning"
                in 12..17 -> "Good afternoon"
                else -> "Good evening"
            }
        }

        val firstName = userName
            .trim()
            .split(whitespaceRegex)
            .firstOrNull { it.isNotEmpty() }

        return if (firstName != null) {
            "$prefix, $firstName"
        } else {
            prefix
        }
    }

    /**
     * Extrai de 1 a 2 iniciais em maiúsculo para o avatar compacto.
     * Retorna `"M"` quando o nome estiver vazio.
     */
    fun extractUserInitials(name: String): String {
        val tokens = name
            .trim()
            .split(whitespaceRegex)
            .filter { it.isNotEmpty() }

        return when {
            tokens.isEmpty() -> "M"
            tokens.size == 1 -> tokens.first().first().uppercaseChar().toString()
            else -> "${tokens.first().first().uppercaseChar()}${tokens.last().first().uppercaseChar()}"
        }
    }
}
