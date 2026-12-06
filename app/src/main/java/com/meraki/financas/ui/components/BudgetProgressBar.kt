package com.meraki.financas.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiSurfaceElevated

/**
 * Barra de progresso animada que adapta a cor automaticamente ao [CategoryType]:
 * - [CategoryType.EXPENSE]: < 80% Acid Lime, 80%..99.9% Atenção (#F5B841), >= 100% Crítico (#FF5C5C).
 * - [CategoryType.GOAL]: sempre Acid Lime, com destaque completo ao atingir 100%.
 */
@Composable
fun BudgetProgressBar(
    progress: Float,
    categoryType: CategoryType,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    paceRatio: Float? = null
) {
    val safeProgress = if (progress.isFinite()) progress.coerceAtLeast(0f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = safeProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "BudgetProgressFraction"
    )

    val targetColor = when (categoryType) {
        CategoryType.EXPENSE -> when {
            safeProgress >= 1.0f -> MerakiAlertCritical
            safeProgress >= 0.80f -> MerakiAlertWarning
            else -> MerakiAcidLime
        }
        CategoryType.GOAL -> MerakiAcidLime
    }

    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 300),
        label = "BudgetProgressColor"
    )

    val isCompletedGoal = categoryType == CategoryType.GOAL && safeProgress >= 1.0f
    val trackBorderColor = if (isCompletedGoal) MerakiAcidLime.copy(alpha = 0.65f) else Color.Transparent
    val hasPaceMarker = paceRatio != null
    val containerHeight = if (hasPaceMarker) height + 4.dp else height

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(MerakiSurfaceElevated)
                .border(
                    width = if (isCompletedGoal) 1.dp else 0.dp,
                    color = trackBorderColor,
                    shape = CircleShape
                )
        ) {
            if (animatedFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(animatedColor)
                )
            }
        }

        if (paceRatio != null) {
            val safePace = if (paceRatio.isFinite()) paceRatio.coerceIn(0f, 1f) else 0f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val markerWidth = 2.dp.toPx()
                val markerHeight = height.toPx() + 2.dp.toPx()
                val centerX = (size.width * safePace)
                    .coerceIn(markerWidth / 2f, (size.width - markerWidth / 2f).coerceAtLeast(markerWidth / 2f))
                val topY = ((size.height - markerHeight) / 2f).coerceAtLeast(0f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(centerX - (markerWidth / 2f), topY),
                    size = Size(markerWidth, markerHeight),
                    cornerRadius = CornerRadius(markerWidth / 2f, markerWidth / 2f)
                )
            }
        }
    }
}
