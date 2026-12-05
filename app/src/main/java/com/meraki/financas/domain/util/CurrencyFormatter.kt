package com.meraki.financas.domain.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Utilitário puro para formatação monetária em Real Brasileiro (pt-BR) e porcentagens.
 * Valores monetários devem trafegar internamente em centavos ([Long]) para evitar imprecisões.
 */
object CurrencyFormatter {

    private val ptBrSymbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))

    private val currencyFormatter = ThreadLocal.withInitial {
        DecimalFormat("#,##0.00", ptBrSymbols)
    }

    const val MASKED_CURRENCY = "R$ •••••"

    /**
     * Formata um valor em centavos ([Long]) para o padrão brasileiro, ex.: `18045L` -> `"R$ 180,45"`.
     */
    fun formatCents(cents: Long): String {
        val isNegative = cents < 0L
        val absoluteReais = abs(cents) / 100.0
        val formattedNumber = requireNotNull(currencyFormatter.get()).format(absoluteReais)
        return if (isNegative) "-R$ $formattedNumber" else "R$ $formattedNumber"
    }

    /**
     * Retorna o valor formatado ou [MASKED_CURRENCY] quando o Modo Privacidade estiver ativo.
     */
    fun formatOrMask(cents: Long, hideValues: Boolean): String =
        if (hideValues) MASKED_CURRENCY else formatCents(cents)

    /**
     * Formata com sinal explícito (`+` para valores positivos) ou oculta no Modo Privacidade.
     */
    fun formatSignedOrMask(cents: Long, hideValues: Boolean): String = when {
        hideValues -> MASKED_CURRENCY
        cents > 0L -> "+${formatCents(cents)}"
        else -> formatCents(cents)
    }

    /**
     * Formata um valor em reais ([Double]) convertendo primeiro para centavos inteiros.
     */
    fun formatCurrency(amount: Double): String = formatCents(reaisToCents(amount))

    /**
     * Converte um valor decimal em reais para centavos ([Long]) com arredondamento seguro.
     */
    fun reaisToCents(amount: Double): Long = (amount * 100.0).roundToLong()

    /**
     * Formata uma porcentagem já em escala 0..100, ex.: `91.4` -> `"91,4%"`.
     */
    fun formatPercentage(percentage: Double, decimals: Int = 1): String {
        require(decimals >= 0) { "O número de casas decimais deve ser >= 0." }
        val pattern = if (decimals == 0) {
            "0"
        } else {
            "0." + "0".repeat(decimals)
        }
        val formatted = DecimalFormat(pattern, ptBrSymbols).format(percentage)
        return "$formatted%"
    }

    /**
     * Formata uma razão (ex.: `0.914f` -> `"91,4%"`).
     */
    fun formatRatioAsPercentage(ratio: Float, decimals: Int = 1): String =
        formatPercentage(ratio.toDouble() * 100.0, decimals)
}
