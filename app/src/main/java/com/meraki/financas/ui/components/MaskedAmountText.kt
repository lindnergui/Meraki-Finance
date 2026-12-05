package com.meraki.financas.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter

/**
 * Exibe um valor monetário com transição suave quando o Modo Privacidade alterna entre visível e oculto.
 */
@Composable
fun MaskedAmountText(
    amountCents: Long,
    hideValues: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    signed: Boolean = false,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
    contentAlignment: Alignment = Alignment.CenterStart
) {
    val formatted = if (signed) {
        CurrencyFormatter.formatSignedOrMask(amountCents, hideValues, currency)
    } else {
        CurrencyFormatter.formatOrMask(amountCents, hideValues, currency)
    }

    AnimatedContent(
        targetState = formatted,
        modifier = modifier,
        contentAlignment = contentAlignment,
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
        },
        label = "MaskedAmountTransition"
    ) { text ->
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign
        )
    }
}
