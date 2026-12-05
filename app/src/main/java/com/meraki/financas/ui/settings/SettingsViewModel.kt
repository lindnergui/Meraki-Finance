package com.meraki.financas.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.backup.BackupManager
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.parser.RawNotificationInput
import com.meraki.financas.domain.usecase.NotificationProcessResult
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.onboarding.IncomeDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

private data class SettingsLocalState(
    val isNotificationAccessGranted: Boolean = false,
    val isPostNotificationsGranted: Boolean = true,
    val activeSheet: SettingsSheet? = null,
    val pendingRestoreJson: String? = null,
    val isBusyBackup: Boolean = false
)

class SettingsViewModel(
    private val budgetRepository: BudgetRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val backupManager: BackupManager,
    private val processIncomingNotificationUseCase: ProcessIncomingNotificationUseCase,
    private val notificationHelper: MerakiNotificationHelper
) : ViewModel() {

    private val localState = MutableStateFlow(SettingsLocalState())

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        budgetRepository.observeAllIncomeSources(),
        budgetRepository.observeCategoriesWithSubcategories(),
        budgetRepository.settingsFlow,
        keywordRuleRepository.observeAllRules(),
        localState
    ) { sources, categoriesWithSubs, settings, rules, local ->
        val categoryMap = categoriesWithSubs.associateBy { it.category.id }
        val subcategoryMap = categoriesWithSubs
            .flatMap { it.subcategories }
            .associateBy { it.id }

        val ruleItems = rules.map { rule ->
            KeywordRuleItem(
                rule = rule,
                categoryName = categoryMap[rule.categoryId]?.category?.name ?: "Categoria",
                subcategoryName = rule.subcategoryId?.let { subcategoryMap[it]?.name }
            )
        }

        val activeIncomeTotal = sources
            .filter { it.isActive }
            .sumOf { it.amountCents }

        SettingsUiState(
            isLoading = false,
            incomeSources = sources,
            totalIncomeCents = activeIncomeTotal,
            categoriesWithSubcategories = categoriesWithSubs,
            settings = settings,
            keywordRules = ruleItems,
            isNotificationAccessGranted = local.isNotificationAccessGranted,
            isPostNotificationsGranted = local.isPostNotificationsGranted,
            activeSheet = local.activeSheet,
            pendingRestoreJson = local.pendingRestoreJson,
            isBusyBackup = local.isBusyBackup
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(isLoading = true)
    )

    fun updatePermissionsStatus(
        notificationListenerGranted: Boolean,
        postNotificationsGranted: Boolean
    ) {
        localState.value = localState.value.copy(
            isNotificationAccessGranted = notificationListenerGranted,
            isPostNotificationsGranted = postNotificationsGranted
        )
    }

    fun openSheet(sheet: SettingsSheet) {
        localState.value = localState.value.copy(activeSheet = sheet)
    }

    fun closeSheet() {
        localState.value = localState.value.copy(activeSheet = null)
    }

    fun showError(message: String) {
        viewModelScope.launch {
            _events.send(SettingsEvent.ShowSnackbar(message = message, isError = true))
        }
    }

    fun saveProfile(userName: String, avatarBadge: String) {
        viewModelScope.launch {
            budgetRepository.setUserName(userName)
            budgetRepository.setUserAvatarBadge(avatarBadge)
            closeSheet()
            _events.send(SettingsEvent.ShowSnackbar("Perfil atualizado."))
        }
    }

    fun setHideValues(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setHideValues(enabled)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setBiometricLockEnabled(enabled)
            _events.send(
                SettingsEvent.ShowSnackbar(
                    if (enabled) "Bloqueio por biometria/PIN ativado." else "Bloqueio desativado."
                )
            )
        }
    }

    fun setLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            budgetRepository.setLockTimeoutSeconds(seconds)
        }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setBlockScreenshots(enabled)
        }
    }

    fun saveIncomeAndCycle(drafts: List<IncomeDraft>, cycleStartDay: Int) {
        val validDrafts = drafts.filter { it.amountCents > 0L }
        if (validDrafts.isEmpty()) {
            viewModelScope.launch {
                _events.send(SettingsEvent.ShowSnackbar("Informe ao menos uma renda maior que zero.", isError = true))
            }
            return
        }

        viewModelScope.launch {
            runCatching {
                val existing = budgetRepository.observeAllIncomeSources().first()
                existing.forEach { budgetRepository.deleteIncomeSource(it.id) }
                validDrafts.forEachIndexed { index, draft ->
                    val name = draft.name.trim().ifEmpty { "Fonte ${index + 1}" }
                    budgetRepository.addIncomeSource(
                        name = name,
                        amountCents = draft.amountCents,
                        isActive = true
                    )
                }
                budgetRepository.setBillingCycleStartDay(cycleStartDay.coerceIn(1, 28))
            }.onSuccess {
                closeSheet()
                _events.send(SettingsEvent.ShowSnackbar("Renda e ciclo atualizados."))
            }.onFailure { error ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.message ?: "Erro ao atualizar renda.",
                        isError = true
                    )
                )
            }
        }
    }

    fun saveBudgetPercentages(percentagesByCategoryId: Map<Long, Int>) {
        viewModelScope.launch {
            budgetRepository.updateCategoryPercentages(percentagesByCategoryId)
                .onSuccess {
                    closeSheet()
                    _events.send(SettingsEvent.ShowSnackbar("Porcentagens atualizadas."))
                }
                .onFailure { error ->
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            error.message ?: "As categorias precisam somar 100%.",
                            isError = true
                        )
                    )
                }
        }
    }

    fun toggleMonitoredPackage(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.toggleMonitoredPackage(packageName, enabled)
        }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setAlertsEnabled(enabled)
        }
    }

    fun setWarningThresholdPercent(percent: Int) {
        viewModelScope.launch {
            budgetRepository.setWarningThresholdPercent(percent)
        }
    }

    fun addKeywordRule(
        rawKeyword: String,
        categoryId: Long,
        subcategoryId: Long?
    ) {
        viewModelScope.launch {
            val saved = keywordRuleRepository.saveRule(
                rawKeyword = rawKeyword,
                categoryId = categoryId,
                subcategoryId = subcategoryId
            )
            if (saved != null) {
                _events.send(SettingsEvent.ShowSnackbar("Regra \"${saved.keyword}\" salva."))
            } else {
                _events.send(SettingsEvent.ShowSnackbar("Informe uma palavra-chave válida.", isError = true))
            }
        }
    }

    fun deleteKeywordRule(ruleId: Long) {
        viewModelScope.launch {
            keywordRuleRepository.deleteRule(ruleId)
            _events.send(SettingsEvent.ShowSnackbar("Regra removida."))
        }
    }

    fun simulateNotification(
        packageName: String,
        title: String,
        text: String
    ) {
        viewModelScope.launch {
            closeSheet()
            val input = RawNotificationInput(
                packageName = packageName,
                title = title,
                text = text,
                bigText = null,
                timestamp = System.currentTimeMillis()
            )
            val hideValues = uiState.value.settings.hideValues
            when (val result = processIncomingNotificationUseCase(input)) {
                is NotificationProcessResult.AutoCategorized -> {
                    result.alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    val amountText = CurrencyFormatter.formatOrMask(result.amountCents, hideValues)
                    val alertText = when (result.alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 ->
                            " (Teto atingido em ${result.alertEvent.categoryName}!)"
                        BudgetAlertLevel.WARNING_80 ->
                            " (Atenção: ${result.alertEvent.categoryName} >= 80%)"
                        else -> ""
                    }
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = "Categorizado automaticamente: ${result.merchantName} ($amountText)$alertText"
                        )
                    )
                }

                is NotificationProcessResult.QueuedAsPending -> {
                    val amountText = CurrencyFormatter.formatOrMask(result.amountCents, hideValues)
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = "Enviado para Pendentes: ${result.merchantName} ($amountText)"
                        )
                    )
                }

                is NotificationProcessResult.Ignored -> {
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = "Ignorado: ${formatIgnoreReason(result.reason)}",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    private fun formatIgnoreReason(reason: String): String = when (reason) {
        ProcessIncomingNotificationUseCase.REASON_PACKAGE_NOT_MONITORED ->
            "App fora da whitelist"
        ProcessIncomingNotificationUseCase.REASON_NOT_A_TRANSACTION ->
            "Notificação ignorada (entrada/ruído ou sem valor)"
        ProcessIncomingNotificationUseCase.REASON_DUPLICATE ->
            "Duplicata detectada na janela de 2 minutos"
        else -> reason
    }

    fun exportJsonToUri(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusyBackup = true)
            runCatching {
                val jsonContent = withContext(Dispatchers.IO) {
                    backupManager.exportToJson()
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                    } ?: error("Não foi possível abrir o arquivo de destino.")
                }
            }.onSuccess {
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(SettingsEvent.ShowSnackbar("Backup JSON exportado com sucesso."))
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.message ?: "Erro ao exportar backup JSON.",
                        isError = true
                    )
                )
            }
        }
    }

    fun stageRestoreJsonFromUri(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusyBackup = true)
            runCatching {
                val content = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Não foi possível ler o arquivo selecionado.")
                }
                BackupManager.decodeAndValidateSnapshot(content).getOrThrow()
                content
            }.onSuccess { validJson ->
                localState.value = localState.value.copy(
                    isBusyBackup = false,
                    pendingRestoreJson = validJson
                )
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.message ?: "Arquivo de backup inválido.",
                        isError = true
                    )
                )
            }
        }
    }

    fun cancelRestore() {
        localState.value = localState.value.copy(pendingRestoreJson = null)
    }

    fun confirmRestore() {
        val json = localState.value.pendingRestoreJson ?: return
        viewModelScope.launch {
            localState.value = localState.value.copy(
                pendingRestoreJson = null,
                isBusyBackup = true
            )
            val result = withContext(Dispatchers.IO) {
                backupManager.restoreFromJson(json)
            }
            localState.value = localState.value.copy(isBusyBackup = false)
            result.onSuccess { summary ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        "Backup restaurado: ${summary.categoriesCount} categorias e ${summary.transactionsCount} lançamentos."
                    )
                )
            }.onFailure { error ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.message ?: "Falha ao restaurar backup.",
                        isError = true
                    )
                )
            }
        }
    }

    fun exportMonthlyCsvToUri(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusyBackup = true)
            runCatching {
                val csvContent = withContext(Dispatchers.IO) {
                    backupManager.exportMonthlyCsv()
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csvContent.toByteArray(Charsets.UTF_8))
                    } ?: error("Não foi possível abrir o arquivo CSV de destino.")
                }
            }.onSuccess {
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(SettingsEvent.ShowSnackbar("Extrato CSV exportado com sucesso."))
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.message ?: "Erro ao exportar extrato CSV.",
                        isError = true
                    )
                )
            }
        }
    }

    fun suggestedBackupFileName(today: LocalDate = LocalDate.now()): String =
        "meraki-financas-backup-%04d-%02d-%02d.json".format(
            Locale.US,
            today.year,
            today.monthValue,
            today.dayOfMonth
        )

    fun suggestedCsvFileName(today: LocalDate = LocalDate.now()): String =
        "meraki-extrato-%04d-%02d.csv".format(
            Locale.US,
            today.year,
            today.monthValue
        )
}
