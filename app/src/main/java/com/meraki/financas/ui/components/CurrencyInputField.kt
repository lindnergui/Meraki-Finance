package com.meraki.financas.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

const val MAX_CURRENCY_CENTS = 99_999_999_999L
private const val MAX_CURRENCY_DIGITS = 11

/**
 * Converte uma string qualquer contendo dígitos digitados da direita para a esquerda em centavos ([Long]).
 * Protege contra overflow limitando ao teto de R$ 999.999.999,99 ([MAX_CURRENCY_CENTS]).
 */
fun parseDigitsToCents(input: String): Long {
    val significantDigits = input.filter { it.isDigit() }.trimStart('0')
    if (significantDigits.isEmpty()) return 0L
    if (significantDigits.length > MAX_CURRENCY_DIGITS) return MAX_CURRENCY_CENTS
    return significantDigits.toLongOrNull()?.coerceAtMost(MAX_CURRENCY_CENTS) ?: MAX_CURRENCY_CENTS
}

@Composable
fun CurrencyInputField(
    amountCents: Long,
    onAmountCentsChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    label: String? = null,
    enabled: Boolean = true,
    isHero: Boolean = false
) {
    val formattedText = CurrencyFormatter.formatCents(amountCents.coerceAtLeast(0L), currency)
    val textFieldValue = TextFieldValue(
        text = formattedText,
        selection = TextRange(formattedText.length)
    )
    val textStyle = if (isHero) {
        MaterialTheme.typography.headlineMedium
    } else {
        MaterialTheme.typography.titleMedium
    }

    OutlinedTextField(
        value = textFieldValue,
        onValueChange = { newValue ->
            val significantDigits = newValue.text.filter { it.isDigit() }.trimStart('0')
            if (significantDigits.length <= MAX_CURRENCY_DIGITS) {
                onAmountCentsChange(parseDigitsToCents(significantDigits))
            }
        },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        textStyle = textStyle,
        label = label?.let { labelText ->
            {
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MerakiSurfaceElevated,
            unfocusedContainerColor = MerakiSurfaceElevated,
            disabledContainerColor = MerakiSurfaceElevated.copy(alpha = 0.6f),
            focusedBorderColor = MerakiAcidLime,
            unfocusedBorderColor = MerakiBorder,
            disabledBorderColor = MerakiBorder.copy(alpha = 0.5f),
            focusedTextColor = MerakiTextPrimary,
            unfocusedTextColor = MerakiTextPrimary,
            disabledTextColor = MerakiTextSecondary,
            focusedLabelColor = MerakiAcidLime,
            unfocusedLabelColor = MerakiTextSecondary,
            cursorColor = MerakiAcidLime
        )
    )
}
