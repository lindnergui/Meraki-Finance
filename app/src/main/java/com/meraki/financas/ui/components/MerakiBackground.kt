package com.meraki.financas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.meraki.financas.ui.theme.MerakiAmbientGlow
import com.meraki.financas.ui.theme.MerakiBackground
import kotlin.math.max

/**
 * Container raiz do aplicativo em fundo #0B0C0B com glow radial ambiente suave (#4A5D1E)
 * posicionado no topo esquerdo/central.
 */
@Composable
fun MerakiBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MerakiBackground)
            .drawBehind {
                val glowCenter = Offset(
                    x = size.width * 0.25f,
                    y = size.height * 0.05f
                )
                val glowRadius = max(size.width, size.height) * 0.65f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MerakiAmbientGlow.copy(alpha = 0.28f),
                            MerakiAmbientGlow.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glowRadius
                    )
                )
            },
        content = content
    )
}
