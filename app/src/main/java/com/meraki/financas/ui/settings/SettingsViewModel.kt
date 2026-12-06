package com.meraki.financas.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.backup.BackupCrypto
import com.meraki.financas.data.backup.BackupManager
import com.meraki.financas.data.diagnostics.LocalCrashLogger
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.report.MonthlyPdfReportGenerator
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.RecurringExpenseRepository
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticsBuffer
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.parser.RawNotificationInput
import com.meraki.financas.domain.usecase.BuildMonthlyPdfReportDataUseCase
import com.meraki.financas.domain.usecase.GenerateDueRecurringExpensesUseCase
import com.meraki.financas.domain.usecase.NotificationProcessResult
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.onboarding.IncomeDraft
import com.meraki.financas.ui.util.UiText
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

private class LocalizedUiException(val uiText: UiText) : Exception()

private fun Throwable.toUiText(@StringRes fallbackResId: Int): UiText =
    (this as? LocalizedUiException)?.uiText
        ?: message?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
        ?: UiText.StringResource(fallbackResId)

private data class SettingsLocalState(
    val isNotificationAccessGranted: Boolean = false,
    val isPostNotificationsGranted: Boolean = true,
    val activeSheet: SettingsSheet? = null,
    val pendingRestoreJson: String? = null,
    val pendingEncryptedRestoreRaw: String? = null,
    val encryptedRestoreError: UiText? = null,
    val isBusyBackup: Boolean = false,
    val lastCrashLog: String? = null
)

private data class BaseSettingsData(
    val sources: List<IncomeSourceEntity>,
    val categoriesWithSubs: List<CategoryWithSubcategories>,
    val settings: BudgetSettings,
    val rules: List<KeywordRuleEntity>
)

class SettingsViewModel(
    private val budgetRepository: BudgetRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val recurringExpenseRepository: RecurringExpenseRepository,
    private val generateDueRecurringExpensesUseCase: GenerateDueRecurringExpensesUseCase,
    private val diagnosticsBuffer: NotificationDiagnosticsBuffer,
    private val backupManager: BackupManager,
    private val processIncomingNotificationUseCase: ProcessIncomingNotificationUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val buildMonthlyPdfReportDataUseCase: BuildMonthlyPdfReportDataUseCase,
    private val monthlyPdfReportGenerator: MonthlyPdfReportGenerator,
    private val currentDateProvider: CurrentDateProvider = CurrentDateProvider(),
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater(),
    private val crashLogger: LocalCrashLogger? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val localState = MutableStateFlow(SettingsLocalState())
    private var pendingExportPassword: CharArray? = null

    init {
        refreshCrashLog()
    }

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val baseDataFlow = combine(
        budgetRepository.observeAllIncomeSources(),
        budgetRepository.observeCategoriesWithSubcategories(),
        budgetRepository.settingsFlow,
        keywordRuleRepository.observeAllRules()
    ) { sources, categoriesWithSubs, settings, rules ->
        BaseSettingsData(
            sources = sources,
            categoriesWithSubs = categoriesWithSubs,
            settings = settings,
            rules = rules
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        baseDataFlow,
        recurringExpenseRepository.observeAll(),
        diagnosticsBuffer.events,
        localState,
        currentDateProvider.currentDate
    ) { base, recurringExpenses, diagnosticEvents, local, today ->
        val categoryMap = base.categoriesWithSubs.associateBy { it.category.id }
        val subcategoryMap = base.categoriesWithSubs
            .flatMap { it.subcategories }
            .associateBy { it.id }

        val fallbackCategory = if (AppLanguage.isPortuguese(localeProvider())) "Categoria" else "Category"
        val ruleItems = base.rules.map { rule ->
            KeywordRuleItem(
                rule = rule,
                categoryName = categoryMap[rule.categoryId]?.category?.name ?: fallbackCategory,
                subcategoryName = rule.subcategoryId?.let { subcategoryMap[it]?.name }
            )
        }

        val activeIncomeTotal = base.sources
            .filter { it.isActive }
            .sumOf { it.amountCents }

        SettingsUiState(
            isLoading = false,
            incomeSources = base.sources,
            totalIncomeCents = activeIncomeTotal,
            categoriesWithSubcategories = base.categoriesWithSubs,
            settings = base.settings,
            currentDate = today,
            keywordRules = ruleItems,
            recurringExpenses = recurringExpenses,
            diagnosticEvents = diagnosticEvents,
            isNotificationAccessGranted = local.isNotificationAccessGranted,
            isPostNotificationsGranted = local.isPostNotificationsGranted,
            activeSheet = local.activeSheet,
            pendingRestoreJson = local.pendingRestoreJson,
            pendingEncryptedRestoreRaw = local.pendingEncryptedRestoreRaw,
            encryptedRestoreError = local.encryptedRestoreError,
            isBusyBackup = local.isBusyBackup,
            lastCrashLog = local.lastCrashLog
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
        localState.update { it.copy(activeSheet = sheet) }
        if (sheet == SettingsSheet.NOTIFICATION_DIAGNOSTICS) {
            refreshCrashLog()
        }
    }

    fun refreshCrashLog() {
        val logger = crashLogger ?: return
        viewModelScope.launch {
            val log = withContext(Dispatchers.IO) { logger.readLastCrash() }
            localState.update { it.copy(lastCrashLog = log) }
        }
    }

    fun clearCrashLog() {
        val logger = crashLogger
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                logger?.clearLastCrash()
            }
            localState.update { it.copy(lastCrashLog = null) }
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.diagnostics_crash_cleared_msg)
                )
            )
        }
    }

    fun closeSheet() {
        localState.value = localState.value.copy(activeSheet = null)
    }

    fun showError(message: String) {
        showError(UiText.DynamicString(message))
    }

    fun showError(message: UiText) {
        viewModelScope.launch {
            _events.send(SettingsEvent.ShowSnackbar(message = message, isError = true))
        }
    }

    fun showInfo(message: UiText) {
        viewModelScope.launch {
            _events.send(SettingsEvent.ShowSnackbar(message = message, isError = false))
        }
    }

    fun saveProfile(userName: String, avatarBadge: String) {
        viewModelScope.launch {
            budgetRepository.setUserName(userName)
            budgetRepository.setUserAvatarBadge(avatarBadge)
            closeSheet()
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.settings_msg_profile_updated)
                )
            )
        }
    }

    fun setHideValues(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setHideValues(enabled)
            widgetUpdater.requestUpdateAll()
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setBiometricLockEnabled(enabled)
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(
                        if (enabled) {
                            R.string.settings_msg_lock_enabled
                        } else {
                            R.string.settings_msg_lock_disabled
                        }
                    )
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

    fun setCurrency(currency: SupportedCurrency) {
        viewModelScope.launch {
            budgetRepository.setCurrency(currency)
            widgetUpdater.requestUpdateAll()
            closeSheet()
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(
                        R.string.settings_msg_currency_changed,
                        currency.localizedLabel(localeProvider())
                    )
                )
            )
        }
    }

    fun saveIncomeAndCycle(
        drafts: List<IncomeDraft>,
        cycleMode: BillingCycleMode,
        cycleStartDay: Int,
        cycleBusinessDay: Int
    ) {
        val validDrafts = drafts.filter { it.amountCents > 0L }
        if (validDrafts.isEmpty()) {
            viewModelScope.launch {
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_income_required),
                        isError = true
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            val fallbackPrefix = if (AppLanguage.isPortuguese(localeProvider())) "Fonte" else "Source"
            runCatching {
                val existing = budgetRepository.observeAllIncomeSources().first()
                existing.forEach { budgetRepository.deleteIncomeSource(it.id) }
                validDrafts.forEachIndexed { index, draft ->
                    val name = draft.name.trim().ifEmpty { "$fallbackPrefix ${index + 1}" }
                    budgetRepository.addIncomeSource(
                        name = name,
                        amountCents = draft.amountCents,
                        isActive = true
                    )
                }
                budgetRepository.setBillingCycleConfig(
                    mode = cycleMode,
                    startDay = cycleStartDay,
                    businessDay = cycleBusinessDay
                )
            }.onSuccess {
                widgetUpdater.requestUpdateAll()
                closeSheet()
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_income_updated)
                    )
                )
            }.onFailure { error ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_income_error),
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
                    widgetUpdater.requestUpdateAll()
                    closeSheet()
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            UiText.StringResource(R.string.settings_msg_budget_updated)
                        )
                    )
                }
                .onFailure { error ->
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            error.toUiText(R.string.settings_msg_budget_sum_error),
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

    fun toggleBankPackages(packages: Set<String>, enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.toggleBankPackages(packages, enabled)
        }
    }

    fun addCustomMonitoredPackage(packageName: String) {
        viewModelScope.launch {
            budgetRepository.addCustomMonitoredPackage(packageName)
                .onSuccess {
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            UiText.StringResource(
                                R.string.settings_msg_package_added,
                                packageName.trim()
                            )
                        )
                    )
                }
                .onFailure { error ->
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = error.toUiText(R.string.settings_msg_package_add_error),
                            isError = true
                        )
                    )
                }
        }
    }

    fun removeCustomMonitoredPackage(packageName: String) {
        viewModelScope.launch {
            budgetRepository.removeCustomMonitoredPackage(packageName)
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.settings_msg_package_removed)
                )
            )
        }
    }

    fun saveRecurringExpense(
        existingId: Long?,
        name: String,
        amountCents: Long,
        categoryId: Long,
        subcategoryId: Long?,
        dayOfMonth: Int,
        notes: String?
    ) {
        viewModelScope.launch {
            runCatching {
                if (existingId == null) {
                    recurringExpenseRepository.create(
                        name = name,
                        amountCents = amountCents,
                        categoryId = categoryId,
                        subcategoryId = subcategoryId,
                        dayOfMonth = dayOfMonth,
                        notes = notes
                    )
                } else {
                    val current = recurringExpenseRepository.getById(existingId)
                    if (current != null) {
                        recurringExpenseRepository.update(
                            current.copy(
                                name = name,
                                amountCents = amountCents,
                                categoryId = categoryId,
                                subcategoryId = subcategoryId,
                                dayOfMonth = dayOfMonth,
                                notes = notes
                            )
                        )
                    }
                }
                generateDueRecurringExpensesUseCase()
            }.onSuccess { generatedCount ->
                if (generatedCount > 0) {
                    widgetUpdater.requestUpdateAll()
                }
                val extra: Any = if (generatedCount > 0) {
                    UiText.StringResource(
                        R.string.settings_msg_recurring_generated_suffix,
                        generatedCount
                    )
                } else {
                    ""
                }
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_recurring_saved, extra)
                    )
                )
            }.onFailure { error ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        message = error.toUiText(R.string.settings_msg_recurring_error),
                        isError = true
                    )
                )
            }
        }
    }

    fun toggleRecurringExpenseActive(expenseId: Long, isActive: Boolean) {
        viewModelScope.launch {
            recurringExpenseRepository.setActive(expenseId, isActive)
            if (isActive && generateDueRecurringExpensesUseCase() > 0) {
                widgetUpdater.requestUpdateAll()
            }
        }
    }

    fun deleteRecurringExpense(expenseId: Long) {
        viewModelScope.launch {
            recurringExpenseRepository.deleteById(expenseId)
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.settings_msg_recurring_removed)
                )
            )
        }
    }

    fun syncRecurringNow() {
        viewModelScope.launch {
            val count = generateDueRecurringExpensesUseCase()
            if (count > 0) {
                widgetUpdater.requestUpdateAll()
            }
            val msg = if (count == 0) {
                UiText.StringResource(R.string.settings_msg_recurring_none_due)
            } else {
                UiText.StringResource(R.string.settings_msg_recurring_generated_count, count)
            }
            _events.send(SettingsEvent.ShowSnackbar(msg))
        }
    }

    fun setDiagnosticsCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            budgetRepository.setDiagnosticsCaptureEnabled(enabled)
        }
    }

    fun clearDiagnostics() {
        viewModelScope.launch {
            diagnosticsBuffer.clear()
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.settings_msg_diagnostics_cleared)
                )
            )
        }
    }

    fun buildDiagnosticsReport(): String =
        diagnosticsBuffer.buildAnonymizedReport(locale = localeProvider())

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
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_rule_saved, saved.keyword)
                    )
                )
            } else {
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_rule_invalid),
                        isError = true
                    )
                )
            }
        }
    }

    fun deleteKeywordRule(ruleId: Long) {
        viewModelScope.launch {
            keywordRuleRepository.deleteRule(ruleId)
            _events.send(
                SettingsEvent.ShowSnackbar(
                    UiText.StringResource(R.string.settings_msg_rule_removed)
                )
            )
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
            val currency = uiState.value.settings.currency
            when (val result = processIncomingNotificationUseCase(input)) {
                is NotificationProcessResult.AutoCategorized -> {
                    result.alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    widgetUpdater.requestUpdateAll()
                    val amountText = CurrencyFormatter.formatOrMask(result.amountCents, hideValues, currency)
                    val alertText: Any = when (result.alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 ->
                            UiText.StringResource(
                                R.string.settings_msg_sim_alert_exceeded,
                                result.alertEvent.categoryName
                            )
                        BudgetAlertLevel.WARNING_80 ->
                            UiText.StringResource(
                                R.string.settings_msg_sim_alert_warning,
                                result.alertEvent.categoryName
                            )
                        else -> ""
                    }
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = UiText.StringResource(
                                R.string.settings_msg_sim_confirmed,
                                result.merchantName,
                                amountText,
                                alertText
                            )
                        )
                    )
                }

                is NotificationProcessResult.QueuedAsPending -> {
                    widgetUpdater.requestUpdateAll()
                    val amountText = CurrencyFormatter.formatOrMask(result.amountCents, hideValues, currency)
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = UiText.StringResource(
                                R.string.settings_msg_sim_pending,
                                result.merchantName,
                                amountText
                            )
                        )
                    )
                }

                is NotificationProcessResult.Ignored -> {
                    _events.send(
                        SettingsEvent.ShowSnackbar(
                            message = UiText.StringResource(
                                R.string.settings_msg_sim_result,
                                formatIgnoreReason(result.reason)
                            ),
                            isError = true
                        )
                    )
                }
            }
        }
    }

    private fun formatIgnoreReason(reason: String): Any = when (reason) {
        ProcessIncomingNotificationUseCase.REASON_PACKAGE_NOT_MONITORED ->
            UiText.StringResource(R.string.settings_msg_sim_unmonitored)
        ProcessIncomingNotificationUseCase.REASON_NOT_A_TRANSACTION ->
            UiText.StringResource(R.string.settings_msg_sim_noise)
        ProcessIncomingNotificationUseCase.REASON_DUPLICATE ->
            UiText.StringResource(R.string.settings_msg_sim_duplicate)
        else -> reason
    }

    fun prepareEncryptedExport(password: CharArray) {
        pendingExportPassword?.fill('\u0000')
        pendingExportPassword = password.copyOf()
        password.fill('\u0000')
        closeSheet()
    }

    fun cancelEncryptedExport() {
        pendingExportPassword?.fill('\u0000')
        pendingExportPassword = null
    }

    fun exportEncryptedJsonToUri(uri: Uri, contentResolver: ContentResolver) {
        val password = pendingExportPassword ?: return
        pendingExportPassword = null
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusyBackup = true)
            runCatching {
                val encryptedContent = withContext(Dispatchers.IO) {
                    backupManager.exportEncryptedJson(password)
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(encryptedContent.toByteArray(Charsets.UTF_8))
                    } ?: throw LocalizedUiException(
                        UiText.StringResource(R.string.settings_msg_file_open_error)
                    )
                }
            }.onSuccess {
                password.fill('\u0000')
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_encrypted_backup_exported)
                    )
                )
            }.onFailure { error ->
                password.fill('\u0000')
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_encrypted_backup_error),
                        isError = true
                    )
                )
            }
        }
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
                    } ?: throw LocalizedUiException(
                        UiText.StringResource(R.string.settings_msg_file_open_error)
                    )
                }
            }.onSuccess {
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_json_backup_exported)
                    )
                )
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_json_backup_error),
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
                    } ?: throw LocalizedUiException(
                        UiText.StringResource(R.string.settings_msg_file_read_error)
                    )
                }
                if (!BackupCrypto.isEncryptedBackup(content)) {
                    BackupManager.decodeAndValidateSnapshot(content).getOrThrow()
                }
                content
            }.onSuccess { rawContent ->
                if (BackupCrypto.isEncryptedBackup(rawContent)) {
                    localState.value = localState.value.copy(
                        isBusyBackup = false,
                        pendingRestoreJson = null,
                        pendingEncryptedRestoreRaw = rawContent,
                        encryptedRestoreError = null,
                        activeSheet = SettingsSheet.RESTORE_ENCRYPTED_PASSWORD
                    )
                } else {
                    localState.value = localState.value.copy(
                        isBusyBackup = false,
                        pendingRestoreJson = rawContent,
                        pendingEncryptedRestoreRaw = null,
                        encryptedRestoreError = null
                    )
                }
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_invalid_backup_file),
                        isError = true
                    )
                )
            }
        }
    }

    fun cancelRestore() {
        localState.value = localState.value.copy(
            pendingRestoreJson = null,
            pendingEncryptedRestoreRaw = null,
            encryptedRestoreError = null,
            activeSheet = if (localState.value.activeSheet == SettingsSheet.RESTORE_ENCRYPTED_PASSWORD) {
                null
            } else {
                localState.value.activeSheet
            }
        )
    }

    fun confirmRestore() {
        val json = localState.value.pendingRestoreJson ?: return
        viewModelScope.launch {
            localState.value = localState.value.copy(
                pendingRestoreJson = null,
                isBusyBackup = true
            )
            val result = withContext(Dispatchers.IO) {
                backupManager.restoreAuto(json)
            }
            localState.value = localState.value.copy(isBusyBackup = false)
            result.onSuccess { summary ->
                widgetUpdater.requestUpdateAll()
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(
                            R.string.settings_msg_backup_restored,
                            summary.categoriesCount,
                            summary.transactionsCount
                        )
                    )
                )
            }.onFailure { error ->
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_backup_restore_failed),
                        isError = true
                    )
                )
            }
        }
    }

    fun confirmEncryptedRestore(password: CharArray) {
        val rawContent = localState.value.pendingEncryptedRestoreRaw ?: run {
            password.fill('\u0000')
            return
        }
        viewModelScope.launch {
            localState.value = localState.value.copy(
                isBusyBackup = true,
                encryptedRestoreError = null
            )
            val result = withContext(Dispatchers.IO) {
                backupManager.restoreAuto(rawContent = rawContent, password = password)
            }
            result.onSuccess { summary ->
                widgetUpdater.requestUpdateAll()
                localState.value = localState.value.copy(
                    isBusyBackup = false,
                    pendingEncryptedRestoreRaw = null,
                    encryptedRestoreError = null,
                    activeSheet = null
                )
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(
                            R.string.settings_msg_backup_restored,
                            summary.categoriesCount,
                            summary.transactionsCount
                        )
                    )
                )
            }.onFailure { error ->
                localState.value = localState.value.copy(
                    isBusyBackup = false,
                    encryptedRestoreError = error.toUiText(R.string.settings_msg_wrong_password)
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
                    } ?: throw LocalizedUiException(
                        UiText.StringResource(R.string.settings_msg_file_open_error)
                    )
                }
            }.onSuccess {
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_csv_exported)
                    )
                )
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_csv_error),
                        isError = true
                    )
                )
            }
        }
    }

    fun exportMonthlyPdfToUri(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusyBackup = true)
            runCatching {
                val reportData = withContext(Dispatchers.IO) {
                    buildMonthlyPdfReportDataUseCase()
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        monthlyPdfReportGenerator.generate(reportData, stream)
                    } ?: throw LocalizedUiException(
                        UiText.StringResource(R.string.settings_msg_file_open_error)
                    )
                }
            }.onSuccess {
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.settings_msg_pdf_exported)
                    )
                )
            }.onFailure { error ->
                localState.value = localState.value.copy(isBusyBackup = false)
                _events.send(
                    SettingsEvent.ShowSnackbar(
                        error.toUiText(R.string.settings_msg_pdf_error),
                        isError = true
                    )
                )
            }
        }
    }

    fun suggestedBackupFileName(today: LocalDate = currentDateProvider.today()): String =
        "meraki-finance-backup-%04d-%02d-%02d.json".format(
            Locale.US,
            today.year,
            today.monthValue,
            today.dayOfMonth
        )

    fun suggestedEncryptedBackupFileName(today: LocalDate = currentDateProvider.today()): String =
        "meraki-finance-backup-%04d-%02d-%02d.enc.json".format(
            Locale.US,
            today.year,
            today.monthValue,
            today.dayOfMonth
        )

    fun suggestedCsvFileName(today: LocalDate = currentDateProvider.today()): String {
        val token = if (AppLanguage.isPortuguese(localeProvider())) "extrato" else "statement"
        return "meraki-finance-$token-%04d-%02d.csv".format(
            Locale.US,
            today.year,
            today.monthValue
        )
    }

    fun suggestedPdfFileName(today: LocalDate = currentDateProvider.today()): String {
        val token = if (AppLanguage.isPortuguese(localeProvider())) "relatorio" else "report"
        return "meraki-finance-$token-%04d-%02d.pdf".format(
            Locale.US,
            today.year,
            today.monthValue
        )
    }
}
