package com.meraki.financas.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.meraki.financas.R
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.util.AppLanguageManager

class MerakiBudgetWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localizedContext = AppLanguageManager.localizedContext(context)
        val provider = WidgetDataProvider.resolveOrNull()
        val state = runCatching { provider?.loadSnapshot() }.getOrNull()
            ?: MerakiWidgetState(isConfigured = false)

        provideContent {
            MerakiBudgetWidgetContent(
                context = localizedContext,
                state = state
            )
        }
    }
}

@Composable
private fun MerakiBudgetWidgetContent(
    context: Context,
    state: MerakiWidgetState
) {
    val openAppAction = MerakiWidgetActions.openMain(context)
    val addExpenseAction = MerakiWidgetActions.openAddTransaction(context)
    val pendingAction = MerakiWidgetActions.openPending(context)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(MerakiWidgetColors.Background)
            .cornerRadius(22.dp)
            .clickable(openAppAction)
            .padding(14.dp)
    ) {
        if (!state.isConfigured) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = context.getString(R.string.widget_brand_full),
                    style = TextStyle(
                        color = ColorProvider(MerakiWidgetColors.AcidLime),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = context.getString(R.string.widget_setup_prompt_full),
                    style = TextStyle(
                        color = ColorProvider(MerakiWidgetColors.TextSecondary),
                        fontSize = 12.sp
                    )
                )
            }
        } else {
            val balanceColor = if (state.remainingCents < 0L) {
                MerakiWidgetColors.AlertCritical
            } else {
                MerakiWidgetColors.TextPrimary
            }

            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.Top
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = context.getString(R.string.widget_available_cycle, state.cycleLabel),
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.TextSecondary),
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = CurrencyFormatter.formatOrMask(state.remainingCents, state.hideValues, state.currency),
                            style = TextStyle(
                                color = ColorProvider(balanceColor),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    Box(
                        modifier = GlanceModifier
                            .background(MerakiWidgetColors.AcidLime)
                            .cornerRadius(16.dp)
                            .clickable(addExpenseAction)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.OnAcidLime),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(10.dp))

                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(MerakiWidgetColors.Surface)
                        .cornerRadius(16.dp)
                        .padding(12.dp)
                ) {
                    state.categories.forEachIndexed { index, category ->
                        val barColor = when {
                            category.type == CategoryType.GOAL -> MerakiWidgetColors.AcidLime
                            category.alertLevel == BudgetAlertLevel.EXCEEDED_100 -> MerakiWidgetColors.AlertCritical
                            category.alertLevel == BudgetAlertLevel.WARNING_80 -> MerakiWidgetColors.AlertWarning
                            else -> MerakiWidgetColors.OliveGreen
                        }

                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            Text(
                                text = category.name,
                                style = TextStyle(
                                    color = ColorProvider(MerakiWidgetColors.TextPrimary),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = "${CurrencyFormatter.formatOrMask(category.spentCents, state.hideValues, state.currency)} / ${CurrencyFormatter.formatOrMask(category.allocatedCents, state.hideValues, state.currency)}",
                                style = TextStyle(
                                    color = ColorProvider(MerakiWidgetColors.TextSecondary),
                                    fontSize = 11.sp
                                ),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = GlanceModifier.height(4.dp))

                        val safeRatio = if (category.usageRatio.isFinite()) {
                            category.usageRatio.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = safeRatio,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .cornerRadius(4.dp),
                            color = ColorProvider(barColor),
                            backgroundColor = ColorProvider(MerakiWidgetColors.SurfaceElevated)
                        )

                        if (index < state.categories.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(8.dp))
                        }
                    }
                }

                if (state.pendingCount > 0) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(MerakiWidgetColors.Surface)
                            .cornerRadius(12.dp)
                            .clickable(pendingAction)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (state.pendingCount == 1) {
                                context.getString(R.string.widget_pending_full_one)
                            } else {
                                context.getString(R.string.widget_pending_full_many, state.pendingCount)
                            },
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.AcidLime),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

class MerakiBudgetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MerakiBudgetWidget()
}
