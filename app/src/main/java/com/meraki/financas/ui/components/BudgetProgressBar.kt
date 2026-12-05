package com.meraki.financas.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    height: Dp = 10.dp
) {
    val safeProgress = progress.coerceAtLeast(0f)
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

    Box(
        modifier = modifier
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
}
