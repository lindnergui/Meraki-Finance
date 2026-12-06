package com.meraki.financas.ui.analytics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.MonthlyHistoryPoint
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.CyclePaceCalculator
import com.meraki.financas.domain.util.CyclePaceInfo
import com.meraki.financas.domain.util.SpendingPaceStatus
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiAmbientGlow
import com.meraki.financas.ui.theme.MerakiOliveGreen
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import kotlin.math.max

private val DONUT_PALETTE = listOf(
    MerakiAcidLime,
    MerakiAlertWarning,
    MerakiOliveGreen,
    Color(0xFF4ECDC4),
    Color(0xFF9B8CFF),
    MerakiAlertCritical
)

@Composable
fun BudgetVsActualChart(
    categories: List<CategoryBudgetSummary>,
    cyclePace: CyclePaceInfo? = null,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    modifier: Modifier = Modifier
) {
    val maxReferenceCents = categories
        .maxOfOrNull { max(it.allocatedCents, it.spentCents) }
        ?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = MerakiOliveGreen.copy(alpha = 0.45f), label = stringResource(R.string.analytics_legend_target))
            ChartLegendDot(color = MerakiAcidLime, label = stringResource(R.string.analytics_legend_actual))
        }

        if (categories.isEmpty()) {
            Text(
                text = stringResource(R.string.analytics_no_categories),
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )
            return
        }

        categories.forEach { summary ->
            val rawTarget = summary.allocatedCents.toFloat() / maxReferenceCents.toFloat()
            val targetRatio = if (rawTarget.isFinite()) rawTarget.coerceIn(0f, 1f) else 0f
            val rawActual = summary.spentCents.toFloat() / maxReferenceCents.toFloat()
            val actualRatio = if (rawActual.isFinite()) rawActual.coerceIn(0f, 1f) else 0f

            val animatedTarget by animateFloatAsState(
                targetValue = targetRatio,
                animationSpec = tween(450),
                label = "TargetBar_${summary.category.id}"
            )
            val animatedActual by animateFloatAsState(
                targetValue = actualRatio,
                animationSpec = tween(550),
                label = "ActualBar_${summary.category.id}"
            )

            val customOrDefaultColor = CategoryIconMapper.accentColorFor(summary.category.colorHex)
            val actualColor = when {
                summary.category.type == CategoryType.GOAL -> customOrDefaultColor
                summary.alertLevel == BudgetAlertLevel.EXCEEDED_100 -> MerakiAlertCritical
                summary.alertLevel == BudgetAlertLevel.WARNING_80 -> MerakiAlertWarning
                else -> customOrDefaultColor
            }

            val paceStatus = if (cyclePace != null) {
                CyclePaceCalculator.evaluateCategoryPace(
                    usageRatio = summary.usageRatio,
                    pace = cyclePace,
                    type = summary.category.type
                )
            } else {
                null
            }
            val showFastPaceHint = paceStatus == SpendingPaceStatus.FAST_PACE &&
                summary.alertLevel != BudgetAlertLevel.EXCEEDED_100
            val showPaceMarker = cyclePace?.isCurrentCycle == true &&
                summary.category.type == CategoryType.EXPENSE &&
                animatedTarget > 0f

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = summary.category.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MerakiTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (showFastPaceHint) {
                            Text(
                                text = stringResource(R.string.analytics_fast_pace_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiAlertWarning,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${CurrencyFormatter.formatOrMask(summary.spentCents, hideValues, currency)} / ${CurrencyFormatter.formatOrMask(summary.allocatedCents, hideValues, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiTextSecondary
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val barHeight = 8.dp.toPx()
                    val gap = 4.dp.toPx()
                    val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

                    // Trilho + barra Meta
                    drawRoundRect(
                        color = MerakiSurfaceElevated,
                        topLeft = Offset.Zero,
                        size = Size(size.width, barHeight),
                        cornerRadius = radius
                    )
                    if (animatedTarget > 0f) {
                        drawRoundRect(
                            color = MerakiOliveGreen.copy(alpha = 0.45f),
                            topLeft = Offset.Zero,
                            size = Size(size.width * animatedTarget, barHeight),
                            cornerRadius = radius
                        )
                    }

                    // Trilho + barra Realizado
                    val secondY = barHeight + gap
                    drawRoundRect(
                        color = MerakiSurfaceElevated,
                        topLeft = Offset(0f, secondY),
                        size = Size(size.width, barHeight),
                        cornerRadius = radius
                    )
                    if (animatedActual > 0f) {
                        drawRoundRect(
                            color = actualColor,
                            topLeft = Offset(0f, secondY),
                            size = Size(size.width * animatedActual, barHeight),
                            cornerRadius = radius
                        )
                    }
                    val activePace = cyclePace?.takeIf { showPaceMarker }
                    if (activePace != null) {
                        val markerWidth = 2.dp.toPx()
                        val markerX = (size.width * animatedTarget * activePace.elapsedRatio)
                            .coerceIn(markerWidth / 2f, (size.width - markerWidth / 2f).coerceAtLeast(markerWidth / 2f))
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.85f),
                            topLeft = Offset(markerX - (markerWidth / 2f), secondY - 1.dp.toPx()),
                            size = Size(markerWidth, barHeight + 2.dp.toPx()),
                            cornerRadius = CornerRadius(markerWidth / 2f, markerWidth / 2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    categories: List<CategoryBudgetSummary>,
    totalSpentCents: Long,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    modifier: Modifier = Modifier
) {
    val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650),
        label = "DonutSweepProgress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(188.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(188.dp)) {
                val strokeWidth = 22.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = MerakiSurfaceElevated,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )

                if (totalSpentCents > 0L) {
                    val nonZeroCategories = categories.filter { it.spentCents > 0L }
                    val gapDegrees = if (nonZeroCategories.size > 1) 4f else 0f
                    val totalGap = gapDegrees * nonZeroCategories.size
                    val availableDegrees = (360f - totalGap).coerceAtLeast(0f)

                    var currentStartAngle = -90f
                    categories.forEachIndexed { index, summary ->
                        if (summary.spentCents > 0L) {
                            val fraction = summary.spentCents.toFloat() / totalSpentCents.toFloat()
                            val sliceSweep = availableDegrees * fraction * sweepProgress
                            val sliceColor = CategoryIconMapper.chartColorFor(summary.category.colorHex, index)

                            if (sliceSweep > 0.5f) {
                                drawArc(
                                    color = sliceColor,
                                    startAngle = currentStartAngle,
                                    sweepAngle = sliceSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            currentStartAngle += (availableDegrees * fraction) + gapDegrees
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.analytics_donut_center_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MerakiTextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                MaskedAmountText(
                    amountCents = totalSpentCents,
                    hideValues = hideValues,
                    currency = currency,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (totalSpentCents > 0L) MerakiTextPrimary else MerakiTextSecondary,
                    contentAlignment = Alignment.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEachIndexed { index, summary ->
                val sliceColor = CategoryIconMapper.chartColorFor(summary.category.colorHex, index)
                val share = if (totalSpentCents > 0L) {
                    (summary.spentCents.toDouble() * 100.0) / totalSpentCents.toDouble()
                } else {
                    0.0
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(sliceColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = summary.category.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = CurrencyFormatter.formatPercentage(share, locale = activeLocale),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                        MaskedAmountText(
                            amountCents = summary.spentCents,
                            hideValues = hideValues,
                            currency = currency,
                            style = MaterialTheme.typography.labelMedium,
                            color = MerakiTextPrimary,
                            contentAlignment = Alignment.CenterEnd
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SixMonthHistoryChart(
    history: List<MonthlyHistoryPoint>,
    selectedIndex: Int,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) return

    val safeIndex = selectedIndex.coerceIn(0, history.lastIndex)
    val selectedPoint = history[safeIndex]
    val maxSpent = history.maxOfOrNull { it.spentCents }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MerakiSurfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = selectedPoint.period.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MerakiAcidLime
                    )
                    Text(
                        text = stringResource(R.string.analytics_chart_tap_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                }
                MaskedAmountText(
                    amountCents = selectedPoint.spentCents,
                    hideValues = hideValues,
                    currency = currency,
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary,
                    contentAlignment = Alignment.CenterEnd
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            history.forEachIndexed { index, point ->
                val isSelected = index == safeIndex
                val targetHeightRatio = if (point.spentCents <= 0L) {
                    0f
                } else {
                    val rawHeight = point.spentCents.toFloat() / maxSpent.toFloat()
                    if (rawHeight.isFinite()) rawHeight.coerceIn(0.08f, 1f) else 0f
                }
                val animatedRatio by animateFloatAsState(
                    targetValue = targetHeightRatio,
                    animationSpec = tween(500),
                    label = "HistoryBar_$index"
                )
                val barColor = when {
                    isSelected -> MerakiAcidLime
                    point.spentCents > 0L -> MerakiAmbientGlow
                    else -> MerakiSurfaceElevated
                }
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectIndex(index) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(26.dp)
                            .weight(1f)
                    ) {
                        val pillRadius = CornerRadius(size.width / 2f, size.width / 2f)
                        drawRoundRect(
                            color = MerakiSurfaceElevated,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = pillRadius
                        )

                        if (animatedRatio > 0f && size.height > 0f) {
                            val minFill = minOf(size.width, size.height)
                            val filledHeight = (size.height * animatedRatio).coerceIn(minFill, size.height)
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(0f, size.height - filledHeight),
                                size = Size(size.width, filledHeight),
                                cornerRadius = pillRadius
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MerakiAcidLime else MerakiTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MerakiTextSecondary
        )
    }
}
