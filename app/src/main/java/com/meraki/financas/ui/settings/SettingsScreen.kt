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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.BuildConfig
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiMonogramLogo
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
                        message = event.message,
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
                        text = "Ajustes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MerakiTextPrimary
                    )
                }

                // Seção 1 — Perfil & Aparência
                item {
                    SettingsSectionTitle("Perfil & Aparência")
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
                                        text = uiState.settings.userName.ifBlank { "Seu perfil local" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = "Personalize seu nome e avatar do dispositivo",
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

                // Seção 2 — Segurança & Privacidade
                item {
                    SettingsSectionTitle("Segurança & Privacidade")
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsSwitchRow(
                            title = "Modo Privacidade",
                            subtitle = "Oculta os valores em reais em todas as telas",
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

                        SettingsSwitchRow(
                            title = "Bloqueio por Biometria / PIN",
                            subtitle = "Exige confirmação de identidade para abrir o app",
                            checked = uiState.settings.biometricLockEnabled,
                            onCheckedChange = { checked ->
                                val canAuth = BiometricAuthHelper.canAuthenticate(context)
                                val hostActivity = activity
                                if (checked && !canAuth) {
                                    viewModel.showError(
                                        "Configure uma biometria ou PIN nas configurações do aparelho."
                                    )
                                } else if (canAuth && hostActivity != null) {
                                    appLockManager.suppressNextBackgroundLock()
                                    BiometricAuthHelper.authenticate(
                                        activity = hostActivity,
                                        title = if (checked) "Ativar bloqueio" else "Desativar bloqueio",
                                        subtitle = "Confirme sua identidade para alterar a proteção",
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
                                text = "Tempo para bloquear ao sair",
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BudgetPreferences.LOCK_TIMEOUT_OPTIONS) { timeoutSeconds ->
                                    val isSelected = timeoutSeconds == uiState.settings.lockTimeoutSeconds
                                    val label = when (timeoutSeconds) {
                                        0 -> "Imediato"
                                        60 -> "1 min"
                                        else -> "5 min"
                                    }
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
                            title = "Proteger tela (bloquear capturas)",
                            subtitle = "Impede capturas de tela e prévia em aplicativos recentes",
                            checked = uiState.settings.blockScreenshots,
                            onCheckedChange = viewModel::setBlockScreenshots
                        )
                    }
                }

                // Seção 3 — Orçamento & Renda
                item {
                    SettingsSectionTitle("Orçamento & Renda")
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        val incomeLabel = CurrencyFormatter.formatOrMask(
                            cents = uiState.totalIncomeCents,
                            hideValues = uiState.settings.hideValues
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "Renda Mensal & Ciclo",
                            subtitle = "$incomeLabel · Início dia ${uiState.settings.billingCycleStartDay}",
                            onClick = { viewModel.openSheet(SettingsSheet.EDIT_INCOME) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.PieChart,
                            title = "Porcentagens das Categorias",
                            subtitle = uiState.percentagesSummary.ifEmpty { "Configurar divisão" },
                            onClick = { viewModel.openSheet(SettingsSheet.EDIT_PERCENTAGES) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Category,
                            title = "Categorias e Subcategorias",
                            subtitle = uiState.categoriesSummary,
                            onClick = onOpenManageCategories
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Repeat,
                            title = "Despesas Fixas Recorrentes",
                            subtitle = uiState.recurringSummary(uiState.settings.hideValues),
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_RECURRING_EXPENSES) }
                        )
                    }
                }

                // Seção 4 — Captura de Notificações & Alertas
                item {
                    SettingsSectionTitle("Captura de Notificações & Alertas")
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
                                    text = "Acesso às Notificações",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = if (listenerGranted) "Ativo" else "Desativado — toque para ativar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = listenerColor
                                )
                            }
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                }
                            ) {
                                Text(
                                    text = if (listenerGranted) "Configurar" else "Ativar",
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
                                        text = "Notificações Push Locais",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = if (postGranted) "Permitido (Android 13+)" else "Permissão necessária para alertas",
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
                                        Text("Permitir", color = MerakiAcidLime)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        SettingsActionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Apps monitorados (Whitelist)",
                            subtitle = uiState.monitoredAppsSummary,
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_MONITORED_APPS) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )

                        SettingsSwitchRow(
                            title = "Ativar alertas de orçamento",
                            subtitle = "Avisa quando categorias de gasto atingem o limiar ou 100%",
                            checked = uiState.settings.alertsEnabled,
                            onCheckedChange = viewModel::setAlertsEnabled
                        )

                        if (uiState.settings.alertsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Limiar de aviso prévio",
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
                    SettingsSectionTitle("Regras de Auto-Aprendizado")
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        val rulesCount = uiState.keywordRules.size
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Palavras-chave salvas ($rulesCount regras)",
                            subtitle = "Gerencie termos aprendidos ou adicione novos",
                            onClick = { viewModel.openSheet(SettingsSheet.MANAGE_KEYWORDS) }
                        )
                    }
                }

                // Seção 6 — Dados & Backup (100% Offline)
                item {
                    SettingsSectionTitle("Dados & Backup (100% Offline)")
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Download,
                            title = "Exportar Backup",
                            subtitle = "Backup criptografado AES-256-GCM ou JSON padrão",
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
                            title = "Restaurar Backup (.json)",
                            subtitle = "Substitui os dados atuais a partir de um backup",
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
                            title = "Exportar Extrato do Mês (.csv)",
                            subtitle = "Planilha compatível com Excel em Português",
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
                            title = "Exportar Relatório Mensal (.pdf)",
                            subtitle = "Resumo executivo, categorias e extrato paginado em A4",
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
                    SettingsSectionTitle("Diagnóstico & Testes")
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Science,
                            title = "Testar captura (Simulador)",
                            subtitle = "Simule notificações de bancos brasileiros no motor local",
                            onClick = { viewModel.openSheet(SettingsSheet.SIMULATE_NOTIFICATION) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MerakiBorder
                        )
                        val diagSubtitle = if (uiState.settings.diagnosticsCaptureEnabled) {
                            "Ativo · ${uiState.diagnosticEvents.size} evento(s) em memória RAM"
                        } else {
                            "Desativado (opt-in · nada é salvo em disco)"
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.BugReport,
                            title = "Diagnóstico de captura (Local / RAM)",
                            subtitle = diagSubtitle,
                            onClick = { viewModel.openSheet(SettingsSheet.NOTIFICATION_DIAGNOSTICS) }
                        )
                    }
                }

                // Seção 8 — Sobre
                item {
                    SettingsSectionTitle("Sobre")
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
                                        text = "Meraki Finance",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = "Open Source",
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
                            text = "Open Source · 100% local e offline. Seus dados financeiros nunca saem deste dispositivo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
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
                initialCycleStartDay = uiState.settings.billingCycleStartDay,
                onSave = viewModel::saveIncomeAndCycle,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.EDIT_PERCENTAGES -> {
            EditBudgetPercentagesSheet(
                categoriesWithSubcategories = uiState.categoriesWithSubcategories,
                totalIncomeCents = uiState.totalIncomeCents,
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
                onSaveExpense = viewModel::saveRecurringExpense,
                onToggleActive = viewModel::toggleRecurringExpenseActive,
                onDeleteExpense = viewModel::deleteRecurringExpense,
                onSyncDueNow = viewModel::syncRecurringNow,
                onDismiss = viewModel::closeSheet
            )
        }

        SettingsSheet.NOTIFICATION_DIAGNOSTICS -> {
            NotificationDiagnosticsSheet(
                captureEnabled = uiState.settings.diagnosticsCaptureEnabled,
                events = uiState.diagnosticEvents,
                hideValues = uiState.settings.hideValues,
                onToggleCapture = viewModel::setDiagnosticsCaptureEnabled,
                onCopyReport = {
                    val report = viewModel.buildDiagnosticsReport()
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("Meraki Finance Diagnóstico", report)
                    )
                    viewModel.showInfo("Relatório anonimizado copiado.")
                },
                onClearEvents = viewModel::clearDiagnostics,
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
                errorMessage = uiState.encryptedRestoreError,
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
                    text = "Restaurar backup?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Todos os dados atuais (rendas, categorias, regras e lançamentos) serão substituídos pelo conteúdo do arquivo selecionado.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) {
                    Text("Restaurar", color = MerakiAcidLime)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelRestore) {
                    Text("Cancelar", color = MerakiTextSecondary)
                }
            }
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

@Composable
private fun merakiSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = MerakiOnAcidLime,
    checkedTrackColor = MerakiAcidLime,
    uncheckedThumbColor = MerakiTextSecondary,
    uncheckedTrackColor = MerakiSurfaceElevated,
    uncheckedBorderColor = MerakiBorder
)
