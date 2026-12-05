package com.meraki.financas.ui.pending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.usecase.CategorizeTransactionUseCase
import com.meraki.financas.domain.usecase.CreateInstallmentTransactionsUseCase
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.SplitPartInput
import com.meraki.financas.domain.usecase.SplitTransactionUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.InstallmentAmountMode
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.util.UiText
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private data class PendingSheetSelection(
    val categorizeTransactionId: Long? = null,
    val splitTransactionId: Long? = null
)

class PendingViewModel(
    private val transactionRepository: TransactionRepository,
    budgetRepository: BudgetRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val notificationParser: NotificationParser,
    private val categorizeTransactionUseCase: CategorizeTransactionUseCase,
    private val createInstallmentTransactionsUseCase: CreateInstallmentTransactionsUseCase,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val splitTransactionUseCase: SplitTransactionUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater(),
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val sheetSelection = MutableStateFlow(PendingSheetSelection())
    private val isNotificationGranted = MutableStateFlow(false)

    private val _events = Channel<PendingEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<PendingUiState> = combine(
        transactionRepository.observePending(),
        budgetRepository.observeCategoriesWithSubcategories(),
        budgetRepository.settingsFlow,
        sheetSelection,
        isNotificationGranted
    ) { pendingList, categoriesWithSubs, settings, selection, granted ->
        val activeLocale = localeProvider()
        val items = pendingList.map { tx ->
            val installmentHint = tx.rawNotificationText?.let { raw ->
                notificationParser.extractInstallmentHint(raw)
            }
            PendingTransactionItem(
                transaction = tx,
                bankLabel = bankDisplayName(tx.sourcePackage, activeLocale),
                suggestedKeyword = notificationParser.suggestKeyword(tx.merchantName),
                detectedInstallments = installmentHint?.totalInstallments,
                amountIsPerInstallment = installmentHint?.amountIsPerInstallment ?: false
            )
        }
        val selectedItem = selection.categorizeTransactionId?.let { id ->
            items.firstOrNull { it.transaction.id == id }
        }
        val splitItem = selection.splitTransactionId?.let { id ->
            items.firstOrNull { it.transaction.id == id }
        }

        PendingUiState(
            isLoading = false,
            items = items,
            categoriesWithSubcategories = categoriesWithSubs,
            selectedForCategorization = selectedItem,
            selectedForSplit = splitItem,
            isNotificationAccessGranted = granted,
            hideValues = settings.hideValues,
            currency = settings.currency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PendingUiState(isLoading = true)
    )

    fun updateNotificationAccess(granted: Boolean) {
        isNotificationGranted.value = granted
    }

    fun openCategorizeSheet(transactionId: Long) {
        sheetSelection.value = PendingSheetSelection(categorizeTransactionId = transactionId)
    }

    fun closeCategorizeSheet() {
        sheetSelection.value = PendingSheetSelection()
    }

    fun openSplitForPending(transactionId: Long) {
        sheetSelection.value = PendingSheetSelection(splitTransactionId = transactionId)
    }

    fun closeSplitSheet() {
        sheetSelection.value = PendingSheetSelection()
    }

    fun categorizePending(
        item: PendingTransactionItem,
        categoryId: Long,
        subcategoryId: Long?,
        saveAsRule: Boolean,
        keyword: String,
        applyToExistingPending: Boolean,
        installmentCount: Int = 1,
        installmentMode: InstallmentAmountMode = InstallmentAmountMode.TOTAL_AMOUNT
    ) {
        viewModelScope.launch {
            runCatching {
                val safeInstallments = installmentCount.coerceAtLeast(1)
                if (safeInstallments > 1) {
                    val alertEvent = createInstallmentTransactionsUseCase.confirmPendingAsInstallments(
                        transaction = item.transaction,
                        categoryId = categoryId,
                        subcategoryId = subcategoryId,
                        totalInstallments = safeInstallments,
                        baseAmountCents = item.transaction.amountCents,
                        amountMode = installmentMode
                    )
                    val savedRule = if (saveAsRule && keyword.isNotBlank()) {
                        keywordRuleRepository.saveRule(
                            rawKeyword = keyword,
                            categoryId = categoryId,
                            subcategoryId = subcategoryId
                        )
                    } else {
                        null
                    }
                    sheetSelection.value = PendingSheetSelection()

                    alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    val locale = localeProvider()
                    val rulePart: Any = savedRule?.let {
                        UiText.StringResource(R.string.pending_msg_rule_saved_suffix, it.keyword)
                    } ?: ""
                    val alertPart: Any = when (alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> UiText.StringResource(
                            R.string.pending_alert_exceeded,
                            alertEvent.categoryName,
                            CurrencyFormatter.formatPercentage(alertEvent.usagePercent, locale = locale)
                        )
                        BudgetAlertLevel.WARNING_80 -> UiText.StringResource(
                            R.string.pending_alert_warning,
                            alertEvent.categoryName,
                            CurrencyFormatter.formatPercentage(alertEvent.usagePercent, locale = locale)
                        )
                        else -> ""
                    }
                    PendingEvent.ShowSnackbar(
                        message = UiText.StringResource(
                            R.string.pending_msg_installments_saved,
                            safeInstallments,
                            rulePart,
                            alertPart
                        ),
                        isWarning = alertEvent?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = alertEvent?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                } else {
                    val result = categorizeTransactionUseCase(
                        transactionId = item.transaction.id,
                        categoryId = categoryId,
                        subcategoryId = subcategoryId,
                        saveAsRule = saveAsRule,
                        keyword = keyword,
                        applyToExistingPending = applyToExistingPending
                    )
                    sheetSelection.value = PendingSheetSelection()

                    val txDate = Instant.ofEpochMilli(item.transaction.timestamp)
                        .atZone(zoneIdProvider())
                        .toLocalDate()
                    val alertEvent = evaluateBudgetAlertUseCase(
                        categoryId = categoryId,
                        referenceDate = txDate
                    )
                    alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    val locale = localeProvider()
                    val countPart: Any = if (result.confirmedCount == 1) {
                        UiText.StringResource(R.string.pending_msg_categorized_one)
                    } else {
                        UiText.StringResource(R.string.pending_msg_categorized_many, result.confirmedCount)
                    }
                    val rulePart: Any = result.savedRuleKeyword?.let {
                        UiText.StringResource(R.string.pending_msg_rule_saved_suffix, it)
                    } ?: ""
                    val alertPart: Any = when (alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> UiText.StringResource(
                            R.string.pending_alert_exceeded,
                            alertEvent.categoryName,
                            CurrencyFormatter.formatPercentage(alertEvent.usagePercent, locale = locale)
                        )
                        BudgetAlertLevel.WARNING_80 -> UiText.StringResource(
                            R.string.pending_alert_warning,
                            alertEvent.categoryName,
                            CurrencyFormatter.formatPercentage(alertEvent.usagePercent, locale = locale)
                        )
                        else -> ""
                    }
                    PendingEvent.ShowSnackbar(
                        message = UiText.StringResource(
                            R.string.pending_msg_categorized_summary,
                            countPart,
                            rulePart,
                            alertPart
                        ),
                        isWarning = alertEvent?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = alertEvent?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                }
            }.onSuccess { event ->
                widgetUpdater.requestUpdateAll()
                _events.send(event)
            }.onFailure { error ->
                _events.send(
                    PendingEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.pending_msg_error_categorize),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun splitPendingTransaction(
        item: PendingTransactionItem,
        parts: List<SplitPartInput>
    ) {
        viewModelScope.launch {
            splitTransactionUseCase(
                existingTransactionId = item.transaction.id,
                totalAmountCents = item.transaction.amountCents,
                merchantName = item.transaction.merchantName,
                timestamp = item.transaction.timestamp,
                parts = parts,
                notes = item.transaction.notes
            ).onSuccess { result ->
                widgetUpdater.requestUpdateAll()
                sheetSelection.value = PendingSheetSelection()
                result.alertEvents.forEach { notificationHelper.notifyBudgetAlert(it) }
                val firstAlert = result.alertEvents.firstOrNull {
                    it.alertLevel == BudgetAlertLevel.EXCEEDED_100
                } ?: result.alertEvents.firstOrNull {
                    it.alertLevel == BudgetAlertLevel.WARNING_80
                }
                val alertPart: Any = when (firstAlert?.alertLevel) {
                    BudgetAlertLevel.EXCEEDED_100 ->
                        UiText.StringResource(R.string.alert_suffix_exceeded, firstAlert.categoryName)
                    BudgetAlertLevel.WARNING_80 ->
                        UiText.StringResource(R.string.alert_suffix_warning, firstAlert.categoryName)
                    else -> ""
                }
                _events.send(
                    PendingEvent.ShowSnackbar(
                        message = UiText.StringResource(
                            R.string.dashboard_msg_split_saved,
                            result.partsCount,
                            alertPart
                        ),
                        isWarning = firstAlert?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = firstAlert?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                )
            }.onFailure { error ->
                _events.send(
                    PendingEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.pending_msg_error_split),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun dismissPending(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.dismissTransaction(transactionId)
            widgetUpdater.requestUpdateAll()
            val current = sheetSelection.value
            if (current.categorizeTransactionId == transactionId ||
                current.splitTransactionId == transactionId
            ) {
                sheetSelection.value = PendingSheetSelection()
            }
            _events.send(
                PendingEvent.ShowSnackbar(
                    message = UiText.StringResource(R.string.pending_msg_dismissed),
                    undoTransactionId = transactionId
                )
            )
        }
    }

    fun undoDismiss(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.restorePendingTransaction(transactionId)
            widgetUpdater.requestUpdateAll()
        }
    }

    companion object {
        fun bankDisplayName(
            packageName: String?,
            locale: Locale = Locale.getDefault()
        ): String {
            val fallback = if (AppLanguage.isPortuguese(locale)) "Notificação" else "Notification"
            return SupportedBankCatalog.displayNameFor(packageName) ?: fallback
        }
    }
}
