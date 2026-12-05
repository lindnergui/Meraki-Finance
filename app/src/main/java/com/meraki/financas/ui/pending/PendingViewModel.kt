package com.meraki.financas.ui.pending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.parser.RawNotificationInput
import com.meraki.financas.domain.usecase.CategorizeTransactionUseCase
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.NotificationProcessResult
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.service.MerakiNotificationHelper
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

class PendingViewModel(
    private val transactionRepository: TransactionRepository,
    budgetRepository: BudgetRepository,
    private val notificationParser: NotificationParser,
    private val categorizeTransactionUseCase: CategorizeTransactionUseCase,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val processIncomingNotificationUseCase: ProcessIncomingNotificationUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : ViewModel() {

    private val selectedTransactionId = MutableStateFlow<Long?>(null)
    private val isSimulateVisible = MutableStateFlow(false)
    private val isNotificationGranted = MutableStateFlow(false)

    private val _events = Channel<PendingEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<PendingUiState> = combine(
        transactionRepository.observePending(),
        budgetRepository.observeCategoriesWithSubcategories(),
        selectedTransactionId,
        isSimulateVisible,
        isNotificationGranted
    ) { pendingList, categoriesWithSubs, selectedId, simulateVisible, granted ->
        val items = pendingList.map { tx ->
            PendingTransactionItem(
                transaction = tx,
                bankLabel = bankDisplayName(tx.sourcePackage),
                suggestedKeyword = notificationParser.suggestKeyword(tx.merchantName)
            )
        }
        val selectedItem = selectedId?.let { id -> items.firstOrNull { it.transaction.id == id } }

        PendingUiState(
            isLoading = false,
            items = items,
            categoriesWithSubcategories = categoriesWithSubs,
            selectedForCategorization = selectedItem,
            isSimulateDialogVisible = simulateVisible,
            isNotificationAccessGranted = granted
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
        selectedTransactionId.value = transactionId
    }

    fun closeCategorizeSheet() {
        selectedTransactionId.value = null
    }

    fun openSimulateDialog() {
        isSimulateVisible.value = true
    }

    fun closeSimulateDialog() {
        isSimulateVisible.value = false
    }

    fun categorizePending(
        item: PendingTransactionItem,
        categoryId: Long,
        subcategoryId: Long?,
        saveAsRule: Boolean,
        keyword: String,
        applyToExistingPending: Boolean
    ) {
        viewModelScope.launch {
            runCatching {
                val result = categorizeTransactionUseCase(
                    transactionId = item.transaction.id,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    saveAsRule = saveAsRule,
                    keyword = keyword,
                    applyToExistingPending = applyToExistingPending
                )
                selectedTransactionId.value = null

                val txDate = Instant.ofEpochMilli(item.transaction.timestamp)
                    .atZone(zoneIdProvider())
                    .toLocalDate()
                val alertEvent = evaluateBudgetAlertUseCase(
                    categoryId = categoryId,
                    referenceDate = txDate
                )
                result to alertEvent
            }.onSuccess { (result, alertEvent) ->
                alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                val countPart = if (result.confirmedCount == 1) {
                    "1 gasto categorizado"
                } else {
                    "${result.confirmedCount} gastos categorizados"
                }
                val rulePart = result.savedRuleKeyword?.let { " · regra \"$it\" salva" }.orEmpty()
                val alertPart = when (alertEvent?.alertLevel) {
                    BudgetAlertLevel.EXCEEDED_100 ->
                        " · ${alertEvent.categoryName} atingiu ${CurrencyFormatter.formatPercentage(alertEvent.usagePercent)}!"
                    BudgetAlertLevel.WARNING_80 ->
                        " · ${alertEvent.categoryName} em ${CurrencyFormatter.formatPercentage(alertEvent.usagePercent)}."
                    else -> ""
                }
                _events.send(
                    PendingEvent.ShowSnackbar(
                        message = "$countPart$rulePart$alertPart",
                        isWarning = alertEvent?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = alertEvent?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                )
            }.onFailure { error ->
                _events.send(
                    PendingEvent.ShowSnackbar(
                        message = error.message ?: "Não foi possível categorizar o gasto.",
                        isCritical = true
                    )
                )
            }
        }
    }

    fun dismissPending(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.dismissTransaction(transactionId)
            if (selectedTransactionId.value == transactionId) {
                selectedTransactionId.value = null
            }
            _events.send(
                PendingEvent.ShowSnackbar(
                    message = "Gasto descartado.",
                    undoTransactionId = transactionId
                )
            )
        }
    }

    fun undoDismiss(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.restorePendingTransaction(transactionId)
        }
    }

    fun simulateNotification(
        packageName: String,
        title: String,
        text: String
    ) {
        viewModelScope.launch {
            isSimulateVisible.value = false
            val input = RawNotificationInput(
                packageName = packageName,
                title = title,
                text = text,
                bigText = null,
                timestamp = System.currentTimeMillis()
            )
            val result = processIncomingNotificationUseCase(input)
            when (result) {
                is NotificationProcessResult.AutoCategorized -> {
                    result.alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    val amountText = CurrencyFormatter.formatCents(result.amountCents)
                    val alertText = when (result.alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 ->
                            " (Teto atingido em ${result.alertEvent.categoryName}!)"
                        BudgetAlertLevel.WARNING_80 ->
                            " (Atenção: ${result.alertEvent.categoryName} >= 80%)"
                        else -> ""
                    }
                    _events.send(
                        PendingEvent.ShowSnackbar(
                            message = "Categorizado automaticamente: ${result.merchantName} ($amountText)$alertText",
                            isWarning = result.alertEvent?.alertLevel == BudgetAlertLevel.WARNING_80,
                            isCritical = result.alertEvent?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                        )
                    )
                }

                is NotificationProcessResult.QueuedAsPending -> {
                    val amountText = CurrencyFormatter.formatCents(result.amountCents)
                    _events.send(
                        PendingEvent.ShowSnackbar(
                            message = "Enviado para Pendentes: ${result.merchantName} ($amountText)"
                        )
                    )
                }

                is NotificationProcessResult.Ignored -> {
                    _events.send(
                        PendingEvent.ShowSnackbar(
                            message = "Ignorado: ${formatIgnoreReason(result.reason)}",
                            isWarning = true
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

    companion object {
        fun bankDisplayName(packageName: String?): String = when (packageName) {
            "com.nu.production" -> "Nubank"
            "com.itau" -> "Itaú"
            "com.itaucard.activity" -> "Itaú Cartões"
            "com.itau.pers" -> "Itaú Personnalité"
            BudgetPreferences.GOOGLE_WALLET_PACKAGE -> "Google Wallet"
            else -> "Notificação"
        }
    }
}
