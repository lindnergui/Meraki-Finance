package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBudgetPercentagesSheet(
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    totalIncomeCents: Long,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    onSave: (Map<Long, Int>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var percentages by remember(categoriesWithSubcategories) {
        mutableStateOf(
            categoriesWithSubcategories.associate { it.category.id to it.category.percentage }
        )
    }

    val total = percentages.values.sum()
    val haptic = LocalHapticFeedback.current
    var previousTotal by remember { mutableIntStateOf(total) }
    LaunchedEffect(total) {
        if (total == 100 && previousTotal != 100) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousTotal = total
    }
    val isExact = total == 100 && categoriesWithSubcategories.isNotEmpty()
    val delta = 100 - total
    val statusColor = if (isExact) MerakiAcidLime else MerakiAlertCritical
    val statusLabel = when {
        total == 100 -> stringResource(R.string.onboarding_allocation_exact)
        delta > 0 -> stringResource(R.string.onboarding_allocation_missing, total, delta)
        else -> stringResource(R.string.onboarding_allocation_excess, total, abs(delta))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_percentages_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = statusColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = statusColor
                    )
                    Text(
                        text = CurrencyFormatter.formatCents(totalIncomeCents, currency),
                        style = MaterialTheme.typography.labelMedium,
                        color = MerakiTextSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categoriesWithSubcategories, key = { "pct_cat_${it.category.id}" }) { item ->
                    val category = item.category
                    val pct = percentages[category.id] ?: category.percentage
                    val allocated = ObserveMonthlyBudgetUseCase.calculateAllocatedCents(
                        totalIncomeCents = totalIncomeCents,
                        percentage = pct
                    )
                    val isGoal = category.type == CategoryType.GOAL

                    MerakiCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MerakiSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(category.iconKey),
                                        contentDescription = null,
                                        tint = MerakiAcidLime,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isGoal) R.string.common_goal_full_label else R.string.common_cap_full_label
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isGoal) MerakiAcidLime else MerakiTextSecondary
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MerakiAcidLime
                                )
                                Text(
                                    text = CurrencyFormatter.formatCents(allocated, currency),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PercentageAdjustButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.onboarding_decrease_percent),
                                enabled = pct > 0,
                                onClick = {
                                    percentages = percentages + (category.id to (pct - 1).coerceAtLeast(0))
                                }
                            )
                            Slider(
                                value = pct.toFloat(),
                                onValueChange = { value ->
                                    percentages = percentages + (category.id to value.roundToInt().coerceIn(0, 100))
                                },
                                valueRange = 0f..100f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MerakiAcidLime,
                                    activeTrackColor = MerakiAcidLime,
                                    inactiveTrackColor = MerakiSurfaceElevated
                                )
                            )
                            PercentageAdjustButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.onboarding_increase_percent),
                                enabled = pct < 100,
                                onClick = {
                                    percentages = percentages + (category.id to (pct + 1).coerceAtMost(100))
                                }
                            )
                        }
                    }
                }
            }

            MerakiPillButton(
                text = stringResource(R.string.edit_percentages_save_cta),
                enabled = isExact,
                onClick = { onSave(percentages) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PercentageAdjustButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MerakiSurfaceElevated,
        border = BorderStroke(1.dp, MerakiBorder),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
