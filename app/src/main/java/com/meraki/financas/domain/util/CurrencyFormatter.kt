package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.SupportedCurrency
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Utilitário puro para formatação monetária multi-moeda e porcentagens.
 * Valores monetários trafegam em centavos inteiros ([Long]) para evitar imprecisões de ponto flutuante.
 */
object CurrencyFormatter {

    private val ptBrSymbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))

    const val MASKED_CURRENCY = "R$ •••••"

    fun maskedCurrency(currency: SupportedCurrency = SupportedCurrency.BRL): String =
        "${currency.symbol} •••••"

    /**
     * Formata um valor em centavos ([Long]) na moeda ativa usando aritmética inteira exata.
     * Ex.: `18045L` -> `"R$ 180,45"` (BRL) ou `"$ 180.45"` (USD).
     */
    fun formatCents(
        cents: Long,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ): String {
        val isNegative = cents < 0L
        val wholePart = if (isNegative) -(cents / 100L) else cents / 100L
        val fracPart = (if (isNegative) -(cents % 100L) else cents % 100L).toInt()
        val formattedWhole = formatThousands(wholePart, currency.groupingSeparator)
        val formattedNumber = "%s%c%02d".format(
            Locale.US,
            formattedWhole,
            currency.decimalSeparator,
            fracPart
        )
        return if (isNegative) {
            "-${currency.symbol} $formattedNumber"
        } else {
            "${currency.symbol} $formattedNumber"
        }
    }

    /**
     * Alias semântico de [formatCents].
     */
    fun format(
        cents: Long,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ): String = formatCents(cents, currency)

    /**
     * Retorna o valor formatado na moeda ativa ou a máscara de privacidade com o símbolo ativo.
     */
    fun formatOrMask(
        cents: Long,
        hideValues: Boolean,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ): String = if (hideValues) maskedCurrency(currency) else formatCents(cents, currency)

    /**
     * Formata com sinal explícito (`+` para valores positivos) ou oculta no Modo Privacidade.
     */
    fun formatSignedOrMask(
        cents: Long,
        hideValues: Boolean,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ): String = when {
        hideValues -> maskedCurrency(currency)
        cents > 0L -> "+${formatCents(cents, currency)}"
        else -> formatCents(cents, currency)
    }

    /**
     * Formata um valor decimal convertendo primeiro para centavos inteiros.
     */
    fun formatCurrency(
        amount: Double,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ): String = formatCents(reaisToCents(amount), currency)

    /**
     * Converte um valor decimal para centavos ([Long]) com arredondamento seguro.
     */
    fun reaisToCents(amount: Double): Long =
        if (amount.isFinite()) (amount * 100.0).roundToLong() else 0L

    /**
     * Formata uma porcentagem já em escala 0..100, ex.: `91.4` -> `"91,4%"`.
     */
    fun formatPercentage(
        percentage: Double,
        decimals: Int = 1,
        locale: Locale = Locale.forLanguageTag("pt-BR")
    ): String {
        require(decimals >= 0) { "O número de casas decimais deve ser >= 0." }
        val pattern = if (decimals == 0) {
            "0"
        } else {
            "0." + "0".repeat(decimals)
        }
        val symbols = if (locale.language.equals("pt", ignoreCase = true)) {
            ptBrSymbols
        } else {
            DecimalFormatSymbols(Locale.US)
        }
        val safePercentage = if (percentage.isFinite()) percentage else 0.0
        val formatted = DecimalFormat(pattern, symbols).format(safePercentage)
        return "$formatted%"
    }

    /**
     * Formata uma razão (ex.: `0.914f` -> `"91,4%"`).
     */
    fun formatRatioAsPercentage(
        ratio: Float,
        decimals: Int = 1,
        locale: Locale = Locale.forLanguageTag("pt-BR")
    ): String =
        formatPercentage(ratio.toDouble() * 100.0, decimals, locale)

    private fun formatThousands(whole: Long, separator: Char): String {
        val digits = whole.toString()
        if (digits.length <= 3) return digits
        val builder = StringBuilder(digits.length + digits.length / 3)
        var groupCount = 0
        for (index in digits.length - 1 downTo 0) {
            if (groupCount > 0 && groupCount % 3 == 0) {
                builder.append(separator)
            }
            builder.append(digits[index])
            groupCount++
        }
        return builder.reverse().toString()
    }
}
