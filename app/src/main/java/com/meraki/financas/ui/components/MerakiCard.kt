package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOliveDark
import com.meraki.financas.ui.theme.MerakiOliveGreen
import com.meraki.financas.ui.theme.MerakiSurface

private val CardShape = RoundedCornerShape(24.dp)

@Composable
fun MerakiCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(1.dp, MerakiBorder)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = CardShape,
            color = MerakiSurface,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = CardShape,
            color = MerakiSurface,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Variação de card de destaque com gradiente sutil em verde-oliva (#8FA842 / #556625)
 * sobre superfície escura para resumos financeiros principais.
 */
@Composable
fun MerakiHighlightCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val highlightBrush = Brush.linearGradient(
        colors = listOf(
            MerakiOliveGreen.copy(alpha = 0.28f),
            MerakiOliveDark.copy(alpha = 0.48f),
            MerakiSurface
        )
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MerakiSurface,
        border = BorderStroke(1.dp, MerakiOliveGreen.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(highlightBrush)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}
