package com.meraki.financas.domain.model

import java.util.Locale

/**
 * Moedas suportadas nativamente pelo Meraki Finance.
 * Altera símbolo, separadores e formatação de exibição mantendo valores em centavos ([Long]).
 */
enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val localeTag: String,
    val decimalSeparator: Char,
    val groupingSeparator: Char,
    val label: String,
    val labelEn: String,
    val shortChipLabel: String
) {
    BRL(
        code = "BRL",
        symbol = "R$",
        localeTag = "pt-BR",
        decimalSeparator = ',',
        groupingSeparator = '.',
        label = "Real Brasileiro (R$)",
        labelEn = "Brazilian Real (R$)",
        shortChipLabel = "R$ BRL"
    ),
    USD(
        code = "USD",
        symbol = "$",
        localeTag = "en-US",
        decimalSeparator = '.',
        groupingSeparator = ',',
        label = "Dólar Americano ($)",
        labelEn = "US Dollar ($)",
        shortChipLabel = "$ USD"
    ),
    EUR(
        code = "EUR",
        symbol = "€",
        localeTag = "de-DE",
        decimalSeparator = ',',
        groupingSeparator = '.',
        label = "Euro (€)",
        labelEn = "Euro (€)",
        shortChipLabel = "€ EUR"
    ),
    GBP(
        code = "GBP",
        symbol = "£",
        localeTag = "en-GB",
        decimalSeparator = '.',
        groupingSeparator = ',',
        label = "Libra Esterlina (£)",
        labelEn = "British Pound (£)",
        shortChipLabel = "£ GBP"
    );

    fun localizedLabel(locale: Locale = Locale.getDefault()): String =
        if (AppLanguage.isPortuguese(locale)) label else labelEn

    companion object {
        fun fromCode(code: String?): SupportedCurrency {
            val normalized = code?.trim()?.uppercase() ?: return BRL
            return entries.firstOrNull { it.code == normalized } ?: BRL
        }
    }
}
