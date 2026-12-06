package com.meraki.financas.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.BuildConfig
import com.meraki.financas.R
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.LanguagePickerDialog
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiMonogramLogo
import com.meraki.financas.ui.components.NotificationPermissionDisclosureDialog
import com.meraki.financas.ui.components.UserAvatarBadge
import com.meraki.financas.ui.pending.SimulateNotificationDialog
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.security.BiometricAuthHelper
import com.meraki.financas.ui.security.findFragmentActivity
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
import com.meraki.financas.ui.util.UiText
import com.meraki.financas.ui.util.formatCycleSummary
import com.meraki.financas.ui.util.labelRes
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onOpenManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
    appLockManager: AppLockManager = koinInject()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastEvent by remember { mutableStateOf<SettingsEvent.ShowSnackbar?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showNotificationDisclosure by remember { mutableStateOf(false) }
    val currentLanguage = AppLanguageManager.currentLanguage(context)

    fun refreshPermissions() {
        val listenerGranted = NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)
        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updatePermissionsStatus(
            notificationListenerGranted = listenerGranted,
            postNotificationsGranted = postNotificationsGranted
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshPermissions()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowSnackbar -> {
                    lastEvent = event
                    snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val postPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportJsonToUri(uri, context.contentResolver)
        }
    }

    val exportEncryptedJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportEncryptedJsonToUri(uri, context.contentResolver)
        } else {
            viewModel.cancelEncryptedExport()
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.stageRestoreJsonFromUri(uri, context.contentResolver)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMonthlyCsvToUri(uri, context.contentResolver)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMonthlyPdfToUri(uri, context.contentResolver)
        }
    }

    val bottomClearance = contentPadding.calculateBottomPadding()
    val listPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = contentPadding.calculateTopPadding(),
        bottom = bottomClearance + 24.dp
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MerakiTextPrimary
                    )
                }

                // Seção 1 — Perfil & Aparência
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_profile))
                }

                item {
                    MerakiCard(
                        onClick = { viewModel.openSheet(SettingsSheet.EDIT_PROFILE) },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                UserAvatarBadge(
                                    userName = uiState.settings.userName,
                                    badgeKey = uiState.settings.userAvatarBadge,
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.settings.userName.ifBlank {
                                            stringResource(R.string.settings_profile_fallback)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_profile_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MerakiTextSecondary
                            )
                        }
                    }
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Language,
                            title = stringResource(R.string.settings_language_title),
                            subtitle = stringResource(currentLanguage.labelRes()),
                            onClick = { showLanguageDialog = true }
                        )
                    }
                }

                // Seção 2 — Segurança & Privacidade
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_security))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_hide_values_title),
                            subtitle = stringResource(R.string.settings_hide_values_subtitle),
                            checked = uiState.settings.hideValues,
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setHideValues(checked)
                            }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        val biometricEnableTitle = stringResource(R.string.settings_biometric_prompt_enable)
                        val biometricDisableTitle = stringResource(R.string.settings_biometric_prompt_disable)
                        val biometricSubtitle = stringResource(R.string.settings_biometric_prompt_subtitle)

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_biometric_title),
                            subtitle = stringResource(R.string.settings_biometric_subtitle),
                            checked = uiState.settings.biometricLockEnabled,
                            onCheckedChange = { checked ->
                                val canAuth = BiometricAuthHelper.canAuthenticate(context)
                                val hostActivity = activity
                                if (checked && !canAuth) {
                                    viewModel.showError(
                                        UiText.StringResource(R.string.settings_biometric_not_enrolled)
                                    )
                                } else if (canAuth && hostActivity != null) {
                                    appLockManager.suppressNextBackgroundLock()
                                    BiometricAuthHelper.authenticate(
                                        activity = hostActivity,
                                        title = if (checked) biometricEnableTitle else biometricDisableTitle,
                                        subtitle = biometricSubtitle,
                                        onSuccess = {
                                            appLockManager.clearBackgroundLockSuppression()
                                            viewModel.setBiometricLockEnabled(checked)
                                            if (!checked) {
                                                appLockManager.onBiometricLockDisabled()
                                            }
                                        },
                                        onError = { error ->
                                            appLockManager.clearBackgroundLockSuppression()
                                            viewModel.showError(error)
                                        },
                                        onCancelled = {
                                            appLockManager.clearBackgroundLockSuppression()
                                        }
                                    )
                                } else if (!checked) {
                                    viewModel.setBiometricLockEnabled(false)
                                    appLockManager.onBiometricLockDisabled()
                                }
                            }
                        )

                        if (uiState.settings.biometricLockEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.settings_lock_timeout_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BudgetPreferences.LOCK_TIMEOUT_OPTIONS) { timeoutSeconds ->
                                    val isSelected = timeoutSeconds == uiState.settings.lockTimeoutSeconds
                                    val label = stringResource(
                                        when (timeoutSeconds) {
                                            0 -> R.string.settings_lock_timeout_immediate
                                            60 -> R.string.settings_lock_timeout_1m
                                            else -> R.string.settings_lock_timeout_5m
                                        }
                                    )
                                    Surface(
                                        onClick = { viewModel.setLockTimeoutSeconds(timeoutSeconds) },
                                        shape = CircleShape,
                                        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                                        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_block_screenshots_title),
                            subtitle = stringResource(R.string.settings_block_screenshots_subtitle),
                            checked = uiState.settings.blockScreenshots,
                            onCheckedChange = viewModel::setBlockScreenshots
                        )
                    }
                }

                // Seção 3 — Orçamento & Renda
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_budget))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        val incomeLabel = CurrencyFormatter.formatOrMask(
                            cents = uiState.totalIncomeCents,
                            hideValues = uiState.settings.hideValues,
                            currency = uiState.settings.currency
                        )
                        val cycleSummary = formatCycleSummary(
                            context = context,
                            mode = uiState.settings.billingCycleMode,
                            fixedDay = uiState.settings.billingCycleStartDay,
                            businessDay = uiState.settings.billingCycleBusinessDay
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.settings_income_cycle_title),
                            subtitle = "$incomeLabel · $cycleSummary",
                            onClick = { viewModel.openSheet(SettingsSheet.EDIT_INCOME) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Payments,
                            title = stringResource(R.string.currency_title),
                            subtitle = stringResource(uiState.settings.currency.labelRes()),
                            onClick = { viewModel.openSheet(SettingsSheet.SELECT_CURRENCY) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.PieChart,
                            title = stringResource(R.string.settings_percentages_title),
                            subtitle = uiState.percentagesSummary.ifEmpty {
                                stringResource(R.string.settings_percentages_empty)
                            },
                            onClick = { viewModel.openSheet(SettingsSheet.EDIT_PERCENTAGES) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.settings_categories_title),
                            subtitle = stringResource(
                                R.string.settings_categories_summary,
                                uiState.categoriesCount,
                                uiState.subcategoriesCount
                            ),
                            onClick = onOpenManageCategories
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        val recurringSubtitle = if (uiState.recurringExpenses.isEmpty()) {
                            stringResource(R.string.settings_recurring_empty_summary)
                        } else {
                            val active = uiState.activeRecurringExpenses
                            val total = CurrencyFormatter.formatOrMask(
                                cents = active.sumOf { it.amountCents },
                                hideValues = uiState.settings.hideValues,
                                currency = uiState.settings.currency
                            )
                            stringResource(R.string.settings_recurring_summary, active.size, total)
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.Repeat,
                            title = stringResource(R.string.settings_recurring_title),
                            subtitle = recurringSubtitle,
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_RECURRING_EXPENSES) }
                        )
                    }
                }

                // Seção 4 — Captura de Notificações & Alertas
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_notifications))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        val listenerGranted = uiState.isNotificationAccessGranted
                        val listenerColor = if (listenerGranted) MerakiAcidLime else MerakiAlertWarning
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_notification_access_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(
                                        if (listenerGranted) {
                                            R.string.settings_notification_access_active
                                        } else {
                                            R.string.settings_notification_access_inactive
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = listenerColor
                                )
                            }
                            TextButton(
                                onClick = { showNotificationDisclosure = true }
                            ) {
                                Text(
                                    text = stringResource(
                                        if (listenerGranted) {
                                            R.string.settings_notification_access_configure
                                        } else {
                                            R.string.settings_notification_access_enable
                                        }
                                    ),
                                    color = MerakiAcidLime
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = MerakiBorder
                            )
                            val postGranted = uiState.isPostNotificationsGranted
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_post_notifications_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(
                                            if (postGranted) {
                                                R.string.settings_post_notifications_granted
                                            } else {
                                                R.string.settings_post_notifications_needed
                                            }
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (postGranted) MerakiTextSecondary else MerakiAlertWarning
                                    )
                                }
                                if (!postGranted) {
                                    TextButton(
                                        onClick = {
                                            postPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_post_notifications_allow),
                                            color = MerakiAcidLime
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        val monitoredSummary = if (uiState.customPackagesCount > 0) {
                            stringResource(
                                R.string.settings_monitored_apps_summary_with_custom,
                                uiState.activeBanksCount,
                                uiState.customPackagesCount
                            )
                        } else {
                            stringResource(
                                R.string.settings_monitored_apps_summary_basic,
                                uiState.activeBanksCount
                            )
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.settings_monitored_apps_title),
                            subtitle = monitoredSummary,
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_MONITORED_APPS) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_alerts_enabled_title),
                            subtitle = stringResource(R.string.settings_alerts_enabled_subtitle),
                            checked = uiState.settings.alertsEnabled,
                            onCheckedChange = viewModel::setAlertsEnabled
                        )

                        if (uiState.settings.alertsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.settings_warning_threshold_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SettingsUiState.WARNING_THRESHOLD_OPTIONS) { threshold ->
                                    val isSelected = threshold == uiState.settings.warningThresholdPercent
                                    Surface(
                                        onClick = { viewModel.setWarningThresholdPercent(threshold) },
                                        shape = CircleShape,
                                        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                                        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                                    ) {
                                        Text(
                                            text = "$threshold%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Seção 5 — Regras de Auto-Aprendizado
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_rules))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        val rulesCount = uiState.keywordRules.size
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.settings_keywords_title, rulesCount),
                            subtitle = stringResource(R.string.settings_keywords_subtitle),
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_KEYWORDS) }
                        )
                    }
                }

                // Seção 6 — Dados & Backup (100% Offline)
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_backup))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Download,
                            title = stringResource(R.string.settings_export_backup_title),
                            subtitle = stringResource(R.string.settings_export_backup_subtitle),
                            onClick = {
                                if (!uiState.isBusyBackup) {
                                    viewModel.openSheet(SettingsSheet.EXPORT_BACKUP_CHOOSER)
                                }
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.settings_restore_backup_title),
                            subtitle = stringResource(R.string.settings_restore_backup_subtitle),
                            onClick = {
                                if (!uiState.isBusyBackup) {
                                    appLockManager.suppressNextBackgroundLock()
                                    restoreJsonLauncher.launch(
                                        arrayOf("application/json", "text/plain", "*/*")
                                    )
                                }
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.TableChart,
                            title = stringResource(R.string.settings_export_csv_title),
                            subtitle = stringResource(R.string.settings_export_csv_subtitle),
                            onClick = {
                                if (!uiState.isBusyBackup) {
                                    appLockManager.suppressNextBackgroundLock()
                                    exportCsvLauncher.launch(viewModel.suggestedCsvFileName())
                                }
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = stringResource(R.string.settings_export_pdf_title),
                            subtitle = stringResource(R.string.settings_export_pdf_subtitle),
                            onClick = {
                                if (!uiState.isBusyBackup) {
                                    appLockManager.suppressNextBackgroundLock()
                                    exportPdfLauncher.launch(viewModel.suggestedPdfFileName())
                                }
                            }
                        )
                    }
                }

                // Seção 7 — Diagnóstico & Testes
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_diagnostics))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Science,
                            title = stringResource(R.string.settings_simulator_title),
                            subtitle = stringResource(R.string.settings_simulator_subtitle),
                            onClick = { viewModel.openSheet(SettingsSheet.SIMULATE_NOTIFICATION) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        val baseDiagSubtitle = if (uiState.settings.diagnosticsCaptureEnabled) {
                            stringResource(
                                R.string.settings_diagnostics_active_summary,
                                uiState.diagnosticEvents.size
                            )
                        } else {
                            stringResource(R.string.settings_diagnostics_inactive_summary)
                        }
                        val diagSubtitle = if (!uiState.lastCrashLog.isNullOrBlank()) {
                            stringResource(R.string.settings_diagnostics_crash_badge, baseDiagSubtitle)
                        } else {
                            baseDiagSubtitle
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.BugReport,
                            title = stringResource(R.string.settings_diagnostics_title),
                            subtitle = diagSubtitle,
                            onClick = { viewModel.openSheet(SettingsSheet.NOTIFICATION_DIAGNOSTICS) }
                        )
                    }
                }

                // Seção 8 — Sobre
                item {
                    SettingsSectionTitle(stringResource(R.string.settings_section_about))
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MerakiMonogramLogo(
                                    modifier = Modifier.size(44.dp),
                                    showBackdrop = true
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.common_open_source),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MerakiAcidLime.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MerakiAcidLime,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.settings_about_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.settings_about_privacy_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiAcidLime
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = bottomClearance + 8.dp)
        ) { data ->
            Snackbar(
                shape = RoundedCornerShape(16.dp),
                containerColor = MerakiSurfaceElevated,
                contentColor = MerakiTextPrimary
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (lastEvent?.isError == true) MerakiAlertCritical else MerakiAcidLime
                )
            }
        }
    }

    when (uiState.activeSheet) {
        SettingsSheet.EDIT_PROFILE -> {
            EditProfileSheet(
                initialUserName = uiState.settings.userName,
                initialAvatarBadge = uiState.settings.userAvatarBadge,
                onSave = viewModel::saveProfile,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.EDIT_INCOME -> {
            EditIncomeSheet(
                initialSources = uiState.incomeSources,
                initialCycleMode = uiState.settings.billingCycleMode,
                initialCycleStartDay = uiState.settings.billingCycleStartDay,
                initialCycleBusinessDay = uiState.settings.billingCycleBusinessDay,
                currency = uiState.settings.currency,
                today = uiState.currentDate,
                onSave = viewModel::saveIncomeAndCycle,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.SELECT_CURRENCY -> {
            CurrencySelectorSheet(
                selectedCurrency = uiState.settings.currency,
                onSelectCurrency = viewModel::setCurrency,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.EDIT_PERCENTAGES -> {
            EditBudgetPercentagesSheet(
                categoriesWithSubcategories = uiState.categoriesWithSubcategories,
                totalIncomeCents = uiState.totalIncomeCents,
                currency = uiState.settings.currency,
                onSave = viewModel::saveBudgetPercentages,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.MANAGE_KEYWORDS -> {
            ManageKeywordsSheet(
                rules = uiState.keywordRules,
                categoriesWithSubcategories = uiState.categoriesWithSubcategories,
                onAddRule = viewModel::addKeywordRule,
                onDeleteRule = viewModel::deleteKeywordRule,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.SIMULATE_NOTIFICATION -> {
            SimulateNotificationDialog(
                onSimulate = viewModel::simulateNotification,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.MANAGE_MONITORED_APPS -> {
            ManageMonitoredAppsSheet(
                monitoredPackages = uiState.settings.monitoredPackages,
                customPackages = uiState.settings.customMonitoredPackages,
                onToggleBankPackages = viewModel::toggleBankPackages,
                onAddCustomPackage = viewModel::addCustomMonitoredPackage,
                onRemoveCustomPackage = viewModel::removeCustomMonitoredPackage,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.MANAGE_RECURRING_EXPENSES -> {
            ManageRecurringExpensesSheet(
                expenses = uiState.recurringExpenses,
                categoriesWithSubcategories = uiState.categoriesWithSubcategories,
                hideValues = uiState.settings.hideValues,
                currency = uiState.settings.currency,
                onSaveExpense = viewModel::saveRecurringExpense,
                onToggleActive = viewModel::toggleRecurringExpenseActive,
                onDeleteExpense = viewModel::deleteRecurringExpense,
                onSyncDueNow = viewModel::syncRecurringNow,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.NOTIFICATION_DIAGNOSTICS -> {
            val clipboardLabel = stringResource(R.string.diagnostics_clipboard_label)
            val crashClipboardLabel = stringResource(R.string.diagnostics_crash_clipboard_label)
            NotificationDiagnosticsSheet(
                captureEnabled = uiState.settings.diagnosticsCaptureEnabled,
                events = uiState.diagnosticEvents,
                lastCrashLog = uiState.lastCrashLog,
                hideValues = uiState.settings.hideValues,
                currency = uiState.settings.currency,
                onToggleCapture = viewModel::setDiagnosticsCaptureEnabled,
                onCopyReport = {
                    val report = viewModel.buildDiagnosticsReport()
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText(clipboardLabel, report)
                    )
                    viewModel.showInfo(UiText.StringResource(R.string.diagnostics_copied_msg))
                },
                onClearEvents = viewModel::clearDiagnostics,
                onCopyCrashLog = {
                    val crash = uiState.lastCrashLog.orEmpty()
                    if (crash.isNotBlank()) {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText(crashClipboardLabel, crash)
                        )
                        viewModel.showInfo(UiText.StringResource(R.string.diagnostics_crash_copied_msg))
                    }
                },
                onClearCrashLog = viewModel::clearCrashLog,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.EXPORT_BACKUP_CHOOSER -> {
            ExportBackupChooserDialog(
                onChooseEncrypted = {
                    viewModel.openSheet(SettingsSheet.EXPORT_ENCRYPTED_PASSWORD)
                },
                onChoosePlainJson = {
                    viewModel.closeSheet()
                    appLockManager.suppressNextBackgroundLock()
                    exportJsonLauncher.launch(viewModel.suggestedBackupFileName())
                },
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.EXPORT_ENCRYPTED_PASSWORD -> {
            ExportEncryptedPasswordDialog(
                onConfirmPassword = { password ->
                    viewModel.prepareEncryptedExport(password)
                    appLockManager.suppressNextBackgroundLock()
                    exportEncryptedJsonLauncher.launch(viewModel.suggestedEncryptedBackupFileName())
                },
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.RESTORE_ENCRYPTED_PASSWORD -> {
            RestoreEncryptedPasswordDialog(
                isBusy = uiState.isBusyBackup,
                errorMessage = uiState.encryptedRestoreError?.asString(),
                onConfirmPassword = viewModel::confirmEncryptedRestore,
                onDismiss = viewModel::cancelRestore
            )
        }

        null -> Unit
    }

    if (uiState.pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            containerColor = MerakiSurface,
            titleContentColor = MerakiTextPrimary,
            textContentColor = MerakiTextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.settings_restore_confirm_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_restore_confirm_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) {
                    Text(stringResource(R.string.settings_restore_confirm_cta), color = MerakiAcidLime)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelRestore) {
                    Text(stringResource(R.string.common_cancel), color = MerakiTextSecondary)
                }
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedLanguage = currentLanguage,
            onSelectLanguage = { selected ->
                AppLanguageManager.setLanguage(context, selected)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showNotificationDisclosure) {
        NotificationPermissionDisclosureDialog(
            onConfirmContinue = {
                showNotificationDisclosure = false
                appLockManager.suppressNextBackgroundLock()
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            },
            onDismiss = { showNotificationDisclosure = false }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MerakiAcidLime,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MerakiTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = merakiSwitchColors()
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MerakiSurface,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MerakiAcidLime,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiTextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MerakiTextSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySelectorSheet(
    selectedCurrency: SupportedCurrency,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.currency_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )
            Text(
                text = stringResource(R.string.settings_currency_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))

            SupportedCurrency.entries.forEach { currency ->
                val isSelected = currency == selectedCurrency
                Surface(
                    onClick = { onSelectCurrency(currency) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MerakiAcidLime.copy(alpha = 0.14f) else MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, if (isSelected) MerakiAcidLime else MerakiBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MerakiAcidLime else MerakiSurface
                            ) {
                                Text(
                                    text = currency.symbol,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(currency.labelRes()),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_currency_example_format,
                                        currency.code,
                                        CurrencyFormatter.formatCents(125_000L, currency)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = MerakiAcidLime,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun merakiSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = MerakiOnAcidLime,
    checkedTrackColor = MerakiAcidLime,
    uncheckedThumbColor = MerakiTextSecondary,
    uncheckedTrackColor = MerakiSurfaceElevated,
    uncheckedBorderColor = MerakiBorder
)
