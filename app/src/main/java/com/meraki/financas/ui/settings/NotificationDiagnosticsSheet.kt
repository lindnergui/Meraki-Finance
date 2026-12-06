package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.domain.diagnostics.DiagnosticStatus
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.labelRes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationDiagnosticsSheet(
    captureEnabled: Boolean,
    events: List<NotificationDiagnosticEvent>,
    hideValues: Boolean,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    onToggleCapture: (Boolean) -> Unit,
    onCopyReport: () -> Unit,
    onClearEvents: () -> Unit,
    onDismiss: () -> Unit,
    lastCrashLog: String? = null,
    onCopyCrashLog: () -> Unit = {},
    onClearCrashLog: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
    val isPtBr = AppLanguage.isPortuguese(activeLocale)
    val timeFormatter = remember(isPtBr) {
        DateTimeFormatter.ofPattern(
            if (isPtBr) "dd/MM HH:mm:ss" else "MM/dd HH:mm:ss",
            Locale.US
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "diag_title") {
                Text(
                    text = stringResource(R.string.diagnostics_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MerakiTextPrimary
                )
            }

            item(key = "diag_toggle") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.diagnostics_capture_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.diagnostics_capture_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = captureEnabled,
                            onCheckedChange = onToggleCapture,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MerakiOnAcidLime,
                                checkedTrackColor = MerakiAcidLime,
                                uncheckedThumbColor = MerakiTextSecondary,
                                uncheckedTrackColor = MerakiSurface,
                                uncheckedBorderColor = MerakiBorder
                            )
                        )
                    }
                }
            }

            item(key = "diag_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MerakiPillButton(
                        text = stringResource(R.string.diagnostics_copy_report),
                        variant = MerakiButtonVariant.Secondary,
                        leadingIcon = Icons.Rounded.ContentCopy,
                        enabled = events.isNotEmpty(),
                        onClick = onCopyReport,
                        modifier = Modifier.weight(1f)
                    )
                    MerakiPillButton(
                        text = stringResource(R.string.diagnostics_clear_log),
                        variant = MerakiButtonVariant.Secondary,
                        leadingIcon = Icons.Rounded.DeleteSweep,
                        enabled = events.isNotEmpty(),
                        onClick = onClearEvents,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (events.isEmpty()) {
                item(key = "diag_empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MerakiSurfaceElevated,
                        border = BorderStroke(1.dp, MerakiBorder)
                    ) {
                        Text(
                            text = stringResource(
                                if (captureEnabled) {
                                    R.string.diagnostics_empty_active
                                } else {
                                    R.string.diagnostics_empty_inactive
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            } else {
                items(events, key = { "diag_${it.id}" }) { event ->
                    val statusColor = when (event.status) {
                        DiagnosticStatus.PARSED_CONFIRMED,
                        DiagnosticStatus.PARSED_PENDING -> MerakiAcidLime
                        DiagnosticStatus.SKIPPED_DUPLICATE -> MerakiAlertWarning
                        DiagnosticStatus.REJECTED_NOISE_OR_UNPARSED -> MerakiAlertCritical
                    }
                    val timeText = Instant.ofEpochMilli(event.timestamp)
                        .atZone(ZoneId.systemDefault())
                        .format(timeFormatter)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MerakiSurfaceElevated,
                        border = BorderStroke(1.dp, MerakiBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = statusColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = stringResource(event.status.labelRes()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }

                            Text(
                                text = "${event.bankDisplayName} (${event.packageName})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextPrimary
                            )

                            if (event.parsedAmountCents != null && !event.parsedMerchant.isNullOrBlank()) {
                                val installTag = event.detectedInstallments?.let { " · ${it}x" }.orEmpty()
                                Text(
                                    text = stringResource(
                                        R.string.diagnostics_parsed_detail,
                                        CurrencyFormatter.formatOrMask(event.parsedAmountCents, hideValues, currency),
                                        "${event.parsedMerchant}$installTag"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MerakiAcidLime
                                )
                            }

                            val previewText = listOf(event.titlePreview, event.bodyPreview)
                                .filter { it.isNotBlank() }
                                .joinToString(" — ")
                            if (previewText.isNotBlank()) {
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MerakiTextSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "diag_crash_section") {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MerakiBorder
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.diagnostics_crash_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (lastCrashLog.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.diagnostics_crash_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        } else {
                            Text(
                                text = lastCrashLog,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MerakiAlertCritical,
                                maxLines = 12,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MerakiPillButton(
                                    text = stringResource(R.string.diagnostics_crash_copy),
                                    variant = MerakiButtonVariant.Secondary,
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    onClick = onCopyCrashLog,
                                    modifier = Modifier.weight(1f)
                                )
                                MerakiPillButton(
                                    text = stringResource(R.string.diagnostics_crash_clear),
                                    variant = MerakiButtonVariant.Secondary,
                                    leadingIcon = Icons.Rounded.DeleteSweep,
                                    onClick = onClearCrashLog,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "diag_close") {
                Spacer(modifier = Modifier.height(2.dp))
                MerakiPillButton(
                    text = stringResource(R.string.common_close),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
