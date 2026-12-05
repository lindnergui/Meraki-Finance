package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CyclePaceCalculator
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.formatBusinessDayBadge
import com.meraki.financas.ui.util.formatDaysCount
import com.meraki.financas.ui.util.labelRes
import java.time.LocalDate

/**
 * Seletor reutilizável do ciclo de salário mensal (Dia fixo, Xº dia útil ou Último dia útil)
 * com prévia ao vivo calculada sobre a data atual do aparelho.
 */
@Composable
fun BillingCycleSelectorCard(
    mode: BillingCycleMode,
    fixedDay: Int,
    businessDay: Int,
    onModeChange: (BillingCycleMode) -> Unit,
    onFixedDayChange: (Int) -> Unit,
    onBusinessDayChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
    val previewPeriod = remember(today, mode, fixedDay, businessDay, activeLocale) {
        BillingCycleCalculator.calculate(
            referenceDate = today,
            billingCycleStartDay = fixedDay,
            mode = mode,
            businessDay = businessDay,
            locale = activeLocale
        )
    }
    val previewPace = remember(previewPeriod, today) {
        CyclePaceCalculator.calculate(
            period = previewPeriod,
            today = today
        )
    }
    val daysUntilNextText = formatDaysCount(previewPace.daysUntilNextCycle)

    MerakiCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = stringResource(R.string.billing_cycle_title),
            style = MaterialTheme.typography.titleSmall,
            color = MerakiTextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.billing_cycle_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MerakiTextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BillingCycleMode.entries, key = { it.name }) { option ->
                val isSelected = option == mode
                Surface(
                    onClick = { onModeChange(option) },
                    shape = CircleShape,
                    color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                    border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                ) {
                    Text(
                        text = stringResource(option.labelRes()),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (mode) {
            BillingCycleMode.FIXED_DAY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.billing_cycle_fixed_day_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CycleStepperButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.billing_cycle_decrease_day),
                            enabled = fixedDay > BillingCycleCalculator.MIN_FIXED_DAY,
                            onClick = { onFixedDayChange(fixedDay - 1) }
                        )
                        Text(
                            text = stringResource(R.string.billing_cycle_day_badge, fixedDay),
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiAcidLime
                        )
                        CycleStepperButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.billing_cycle_increase_day),
                            enabled = fixedDay < BillingCycleCalculator.MAX_FIXED_DAY,
                            onClick = { onFixedDayChange(fixedDay + 1) }
                        )
                    }
                }
            }

            BillingCycleMode.NTH_BUSINESS_DAY -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.billing_cycle_business_day_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CycleStepperButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.billing_cycle_decrease_business_day),
                                enabled = businessDay > BillingCycleCalculator.MIN_BUSINESS_DAY,
                                onClick = { onBusinessDayChange(businessDay - 1) }
                            )
                            Text(
                                text = formatBusinessDayBadge(businessDay),
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiAcidLime
                            )
                            CycleStepperButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.billing_cycle_increase_business_day),
                                enabled = businessDay < BillingCycleCalculator.MAX_BUSINESS_DAY,
                                onClick = { onBusinessDayChange(businessDay + 1) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isFifthSelected = businessDay == 5
                        Surface(
                            onClick = { onBusinessDayChange(5) },
                            shape = CircleShape,
                            color = if (isFifthSelected) MerakiAcidLime.copy(alpha = 0.16f) else MerakiSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isFifthSelected) MerakiAcidLime else MerakiBorder
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.billing_cycle_business_day_shortcut),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isFifthSelected) MerakiAcidLime else MerakiTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            BillingCycleMode.LAST_BUSINESS_DAY -> {
                Text(
                    text = stringResource(R.string.billing_cycle_last_business_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MerakiSurfaceElevated,
            border = BorderStroke(1.dp, MerakiBorder)
        ) {
            Text(
                text = stringResource(
                    R.string.billing_cycle_preview_summary,
                    previewPeriod.rangeLabel,
                    daysUntilNextText
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MerakiAcidLime,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun CycleStepperButton(
    icon: ImageVector,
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
