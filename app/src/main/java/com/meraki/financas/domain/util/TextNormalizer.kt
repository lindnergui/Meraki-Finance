package com.meraki.financas.domain.util

import java.text.Normalizer
import java.util.Locale

/**
 * Normalizador puro de textos para comparação determinística e match de palavras-chave.
 */
object TextNormalizer {

    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    /**
     * Remove acentos, converte para minúsculas e colapsa espaços múltiplos.
     */
    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        val withoutAccents = diacriticsRegex.replace(decomposed, "")
        return whitespaceRegex.replace(withoutAccents.trim(), " ").lowercase(Locale.ROOT)
    }
}
