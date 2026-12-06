package com.meraki.financas.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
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
import com.meraki.financas.MainActivity
import com.meraki.financas.R
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.util.AppLanguageManager

internal object MerakiWidgetColors {
    val Background = Color(0xFF0B0C0B)
    val Surface = Color(0xFF171916)
    val SurfaceElevated = Color(0xFF222520)
    val AcidLime = Color(0xFFD9FF66)
    val OliveGreen = Color(0xFF8FA842)
    val AlertWarning = Color(0xFFF5B841)
    val AlertCritical = Color(0xFFFF5C5C)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E938B)
    val OnAcidLime = Color(0xFF0B0C0B)
}

internal object MerakiWidgetActions {
    fun openMain(context: Context): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.meraki.financas.WIDGET_OPEN_MAIN"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return actionStartActivity(intent)
    }

    fun openAddTransaction(context: Context): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.meraki.financas.WIDGET_ADD_TRANSACTION"
            putExtra(MainActivity.EXTRA_OPEN_ADD_TRANSACTION, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return actionStartActivity(intent)
    }

    fun openPending(context: Context): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.meraki.financas.WIDGET_OPEN_PENDING"
            putExtra(MerakiNotificationHelper.EXTRA_NAVIGATE_TO_PENDING, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return actionStartActivity(intent)
    }
}

class MerakiCompactWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localizedContext = AppLanguageManager.localizedContext(context)
        val provider = WidgetDataProvider.resolveOrNull()
        val state = runCatching { provider?.loadSnapshot() }.getOrNull()
            ?: MerakiWidgetState(isConfigured = false)

        provideContent {
            MerakiCompactWidgetContent(
                context = localizedContext,
                state = state
            )
        }
    }
}

@Composable
private fun MerakiCompactWidgetContent(
    context: Context,
    state: MerakiWidgetState
) {
    val openAppAction = MerakiWidgetActions.openMain(context)
    val addExpenseAction = MerakiWidgetActions.openAddTransaction(context)
    val pendingAction = MerakiWidgetActions.openPending(context)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(MerakiWidgetColors.Surface)
            .cornerRadius(20.dp)
            .clickable(openAppAction)
            .padding(14.dp)
    ) {
        if (!state.isConfigured) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = context.getString(R.string.widget_brand_compact),
                    style = TextStyle(
                        color = ColorProvider(MerakiWidgetColors.AcidLime),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = context.getString(R.string.widget_setup_prompt_compact),
                    style = TextStyle(
                        color = ColorProvider(MerakiWidgetColors.TextSecondary),
                        fontSize = 12.sp
                    ),
                    maxLines = 2
                )
            }
        } else {
            val balanceColor = if (state.remainingCents < 0L) {
                MerakiWidgetColors.AlertCritical
            } else {
                MerakiWidgetColors.TextPrimary
            }
            val progress = if (state.totalIncomeCents > 0L) {
                val raw = state.totalSpentCents.toFloat() / state.totalIncomeCents.toFloat()
                if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
            } else {
                0f
            }
            val progressColor = when {
                progress >= 1f -> MerakiWidgetColors.AlertCritical
                progress >= 0.8f -> MerakiWidgetColors.AlertWarning
                else -> MerakiWidgetColors.AcidLime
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
                            text = context.getString(R.string.widget_brand_compact),
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.AcidLime),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = state.cycleLabel,
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.TextSecondary),
                                fontSize = 11.sp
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
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(MerakiWidgetColors.OnAcidLime),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                Text(
                    text = CurrencyFormatter.formatOrMask(state.remainingCents, state.hideValues, state.currency),
                    style = TextStyle(
                        color = ColorProvider(balanceColor),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .cornerRadius(4.dp),
                    color = ColorProvider(progressColor),
                    backgroundColor = ColorProvider(MerakiWidgetColors.SurfaceElevated)
                )

                if (state.pendingCount > 0) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(MerakiWidgetColors.SurfaceElevated)
                            .cornerRadius(12.dp)
                            .clickable(pendingAction)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (state.pendingCount == 1) {
                                context.getString(R.string.widget_pending_short_one)
                            } else {
                                context.getString(R.string.widget_pending_short_many, state.pendingCount)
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

class MerakiCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MerakiCompactWidget()
}
