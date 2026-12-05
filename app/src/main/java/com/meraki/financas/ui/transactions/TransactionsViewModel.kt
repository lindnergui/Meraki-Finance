package com.meraki.financas.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.usecase.SearchTransactionsUseCase
import com.meraki.financas.domain.usecase.SplitPartInput
import com.meraki.financas.domain.usecase.SplitTransactionUseCase
import com.meraki.financas.domain.usecase.TransactionOriginFilter
import com.meraki.financas.domain.usecase.TransactionPeriodFilter
import com.meraki.financas.domain.usecase.TransactionSearchFilter
import com.meraki.financas.domain.usecase.TransactionSortOrder
import com.meraki.financas.domain.usecase.UpdateTransactionUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.TextNormalizer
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

private data class TransactionsSheetState(
    val editingTransactionId: Long? = null,
    val splittingTransactionId: Long? = null
)

class TransactionsViewModel(
    searchTransactionsUseCase: SearchTransactionsUseCase,
    private val updateTransactionUseCase: UpdateTransactionUseCase,
    private val splitTransactionUseCase: SplitTransactionUseCase,
    private val transactionRepository: TransactionRepository,
    budgetRepository: BudgetRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val notificationParser: NotificationParser,
    private val notificationHelper: MerakiNotificationHelper,
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater(),
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val filterFlow = MutableStateFlow(TransactionSearchFilter())
    private val sheetState = MutableStateFlow(TransactionsSheetState())

    private val _events = Channel<TransactionsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<TransactionsUiState> = combine(
        searchTransactionsUseCase(filterFlow),
        budgetRepository.settingsFlow,
        keywordRuleRepository.observeAllRules(),
        filterFlow,
        sheetState
    ) { result, settings, rules, filter, sheets ->
        val editItem = sheets.editingTransactionId?.let { id ->
            result.items.firstOrNull { it.transaction.id == id }
        }
        val splitItem = sheets.splittingTransactionId?.let { id ->
            result.items.firstOrNull { it.transaction.id == id }
        }

        TransactionsUiState(
            isLoading = false,
            filter = filter,
            result = result,
            hideValues = settings.hideValues,
            currency = settings.currency,
            keywordNormalizedSet = rules.map { it.keyword }.toSet(),
            selectedForEdit = editItem,
            selectedForSplit = splitItem
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState(isLoading = true)
    )

    fun updateQuery(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun selectPeriod(period: TransactionPeriodFilter) {
        filterFlow.update { it.copy(period = period) }
    }

    fun selectCategory(categoryId: Long?) {
        filterFlow.update { it.copy(categoryId = categoryId) }
    }

    fun selectOrigin(origin: TransactionOriginFilter) {
        filterFlow.update { it.copy(origin = origin) }
    }

    fun selectSortOrder(sortOrder: TransactionSortOrder) {
        filterFlow.update { it.copy(sortOrder = sortOrder) }
    }

    fun clearFilters() {
        filterFlow.value = TransactionSearchFilter()
    }

    fun openEditSheet(transactionId: Long) {
        sheetState.value = TransactionsSheetState(editingTransactionId = transactionId)
    }

    fun closeEditSheet() {
        sheetState.update { it.copy(editingTransactionId = null) }
    }

    fun openSplitFromEdit() {
        val currentId = sheetState.value.editingTransactionId ?: return
        sheetState.value = TransactionsSheetState(splittingTransactionId = currentId)
    }

    fun closeSplitSheet() {
        sheetState.update { it.copy(splittingTransactionId = null) }
    }

    fun suggestKeyword(merchantName: String): String =
        notificationParser.suggestKeyword(merchantName)

    fun isExactKeywordSaved(keyword: String): Boolean {
        val normalized = TextNormalizer.normalize(keyword)
        return normalized.isNotEmpty() && normalized in uiState.value.keywordNormalizedSet
    }

    fun saveEditedTransaction(
        transactionId: Long,
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?
    ) {
        viewModelScope.launch {
            updateTransactionUseCase(
                transactionId = transactionId,
                amountCents = amountCents,
                merchantName = merchantName,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                timestamp = timestamp,
                notes = notes
            ).onSuccess { alertEvent ->
                widgetUpdater.requestUpdateAll()
                sheetState.value = TransactionsSheetState()
                if (alertEvent != null) {
                    notificationHelper.notifyBudgetAlert(alertEvent)
                    val percent = CurrencyFormatter.formatPercentage(
                        percentage = alertEvent.usagePercent,
                        locale = localeProvider()
                    )
                    val message = when (alertEvent.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> UiText.StringResource(
                            R.string.dashboard_msg_tx_updated_exceeded,
                            alertEvent.categoryName,
                            percent
                        )
                        BudgetAlertLevel.WARNING_80 -> UiText.StringResource(
                            R.string.dashboard_msg_tx_updated_warning,
                            alertEvent.categoryName,
                            percent
                        )
                        else -> UiText.StringResource(R.string.dashboard_msg_tx_updated)
                    }
                    _events.send(
                        TransactionsEvent.ShowSnackbar(
                            message = message,
                            isWarning = alertEvent.alertLevel == BudgetAlertLevel.WARNING_80,
                            isCritical = alertEvent.alertLevel == BudgetAlertLevel.EXCEEDED_100
                        )
                    )
                } else {
                    _events.send(TransactionsEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_tx_updated)))
                }
            }.onFailure { error ->
                _events.send(
                    TransactionsEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.dashboard_msg_error_update_tx),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun confirmSplit(parts: List<SplitPartInput>) {
        val item = uiState.value.selectedForSplit ?: return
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
                sheetState.value = TransactionsSheetState()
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
                    TransactionsEvent.ShowSnackbar(
                        message = UiText.StringResource(R.string.dashboard_msg_split_saved, result.partsCount, alertPart),
                        isWarning = firstAlert?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = firstAlert?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                )
            }.onFailure { error ->
                _events.send(
                    TransactionsEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.dashboard_msg_error_split_tx),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun createAutoRule(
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
                    TransactionsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.transactions_msg_rule_created, saved.keyword)
                    )
                )
            } else {
                _events.send(
                    TransactionsEvent.ShowSnackbar(
                        message = UiText.StringResource(R.string.transactions_msg_error_create_rule),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.deleteById(transactionId)
            widgetUpdater.requestUpdateAll()
            sheetState.value = TransactionsSheetState()
            _events.send(TransactionsEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_tx_deleted)))
        }
    }

    fun deleteInstallmentsFrom(installmentGroupId: String, fromInstallmentNumber: Int) {
        viewModelScope.launch {
            transactionRepository.deleteFutureInstallments(
                installmentGroupId = installmentGroupId,
                fromInstallmentNumber = fromInstallmentNumber
            )
            widgetUpdater.requestUpdateAll()
            sheetState.value = TransactionsSheetState()
            _events.send(TransactionsEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_installments_deleted)))
        }
    }
}
