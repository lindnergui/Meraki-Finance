package com.meraki.financas.domain.model

import java.util.Locale

/**
 * Idioma selecionado dentro do app (EN ou PT-BR) ou herdado do sistema.
 */
enum class AppLanguage(
    val tag: String?,
    val nativeName: String,
    val shortCode: String,
) {
    SYSTEM(
        tag = null,
        nativeName = "System / Sistema",
        shortCode = "Auto",
    ),
    PT_BR(
        tag = "pt-BR",
        nativeName = "Português (Brasil)",
        shortCode = "PT",
    ),
    EN(
        tag = "en",
        nativeName = "English",
        shortCode = "EN",
    );

    fun toLocale(systemLocale: Locale = Locale.getDefault()): Locale =
        when (this) {
            SYSTEM -> systemLocale
            PT_BR -> Locale.forLanguageTag("pt-BR")
            EN -> Locale.ENGLISH
        }

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val normalized = tag?.trim()?.lowercase()?.replace('_', '-').orEmpty()
            return when {
                normalized.isBlank() -> SYSTEM
                normalized == "pt" || normalized.startsWith("pt-") -> PT_BR
                normalized == "en" || normalized.startsWith("en-") -> EN
                else -> SYSTEM
            }
        }

        fun isPortuguese(locale: Locale = Locale.getDefault()): Boolean =
            locale.language.equals("pt", ignoreCase = true)
    }
}
