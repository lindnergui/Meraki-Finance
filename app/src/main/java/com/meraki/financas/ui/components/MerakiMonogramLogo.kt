package com.meraki.financas.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBackground
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOliveGreen

private const val LOGO_VIEWPORT = 108f
private val LogoBackdropGlowColor = Color(0xFF2E3B14)

/**
 * Desenha em Canvas a identidade vetorial oficial do Meraki Finanças
 * (mesma geometria proporcional do icone adaptativo de 108x108).
 */
@Composable
fun MerakiMonogramLogo(
    modifier: Modifier = Modifier.size(48.dp),
    showBackdrop: Boolean = false
) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        val originX = (size.width - side) / 2f
        val originY = (size.height - side) / 2f
        fun sx(x: Float) = originX + (x / LOGO_VIEWPORT) * side
        fun sy(y: Float) = originY + (y / LOGO_VIEWPORT) * side

        if (showBackdrop) {
            val radius = side * 0.28f
            drawRoundRect(
                color = MerakiBackground,
                topLeft = Offset(originX, originY),
                size = androidx.compose.ui.geometry.Size(side, side),
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(LogoBackdropGlowColor, Color.Transparent),
                    center = Offset(sx(54f), sy(54f)),
                    radius = (48f / LOGO_VIEWPORT) * side
                ),
                topLeft = Offset(originX, originY),
                size = androidx.compose.ui.geometry.Size(side, side),
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRoundRect(
                color = MerakiBorder,
                topLeft = Offset(originX, originY),
                size = androidx.compose.ui.geometry.Size(side, side),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = (1.5f / LOGO_VIEWPORT) * side)
            )
        }

        // Pico secundario em Verde Oliva (alpha 0.65)
        val backPath = Path().apply {
            moveTo(sx(40f), sy(63f))
            lineTo(sx(54f), sy(42f))
            lineTo(sx(68f), sy(63f))
        }
        drawPath(
            path = backPath,
            color = MerakiOliveGreen.copy(alpha = 0.65f),
            style = Stroke(
                width = (6f / LOGO_VIEWPORT) * side,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Monograma frontal M em Acid Lime
        val frontMainPath = Path().apply {
            moveTo(sx(33f), sy(72f))
            lineTo(sx(33f), sy(36f))
            lineTo(sx(54f), sy(60f))
            lineTo(sx(75f), sy(36f))
        }
        drawPath(
            path = frontMainPath,
            color = MerakiAcidLime,
            style = Stroke(
                width = (6.5f / LOGO_VIEWPORT) * side,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        val frontRightStemPath = Path().apply {
            moveTo(sx(75f), sy(49f))
            lineTo(sx(75f), sy(72f))
        }
        drawPath(
            path = frontRightStemPath,
            color = MerakiAcidLime,
            style = Stroke(
                width = (6.5f / LOGO_VIEWPORT) * side,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
