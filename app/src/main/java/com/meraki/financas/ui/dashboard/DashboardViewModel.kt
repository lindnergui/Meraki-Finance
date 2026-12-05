package com.meraki.financas.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.usecase.CreateInstallmentTransactionsUseCase
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.usecase.SplitPartInput
import com.meraki.financas.domain.usecase.SplitTransactionUseCase
import com.meraki.financas.domain.usecase.UpdateTransactionUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.domain.util.InstallmentAmountMode
import com.meraki.financas.domain.util.TextNormalizer
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.util.UiText
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private data class DashboardSheetState(
    val selectedCategoryId: Long? = null,
    val selectedTransactionId: Long? = null,
    val splittingTransactionId: Long? = null,
    val isAddSheetVisible: Boolean = false,
    val isEditProfileSheetVisible: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val observeMonthlyBudgetUseCase: ObserveMonthlyBudgetUseCase,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val notificationParser: NotificationParser,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val createInstallmentTransactionsUseCase: CreateInstallmentTransactionsUseCase,
    private val updateTransactionUseCase: UpdateTransactionUseCase,
    private val splitTransactionUseCase: SplitTransactionUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider = CurrentDateProvider(),
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater(),
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val monthOffset = MutableStateFlow(0)
    private val sheetState = MutableStateFlow(DashboardSheetState())

    private val _events = Channel<DashboardEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<DashboardUiState> = monthOffset
        .flatMapLatest { offset ->
            observeMonthlyBudgetUseCase.observeForOffset(offset).flatMapLatest { overview ->
                val rulesAndSheets = combine(
                    keywordRuleRepository.observeAllRules(),
                    sheetState
                ) { rules, sheets ->
                    rules.map { it.keyword }.toSet() to sheets
                }

                combine(
                    budgetRepository.observeCategoriesWithSubcategories(),
                    transactionRepository.observeConfirmedInPeriod(
                        startMillis = overview.period.startMillis,
                        endMillis = overview.period.endMillis
                    ),
                    budgetRepository.settingsFlow,
                    rulesAndSheets
                ) { categoriesWithSubs, confirmedTransactions, settings, (keywords, sheets) ->
                    val isPt = AppLanguage.isPortuguese(localeProvider())
                    val uncategorizedLabel = if (isPt) "Sem categoria" else "Uncategorized"
                    val categoryMap = categoriesWithSubs.associateBy { it.category.id }
                    val subcategoryMap = categoriesWithSubs
                        .flatMap { it.subcategories }
                        .associateBy { it.id }

                    val transactionItems = confirmedTransactions.map { tx ->
                        val cat = tx.categoryId?.let { categoryMap[it]?.category }
                        val sub = tx.subcategoryId?.let { subcategoryMap[it] }
                        DashboardTransactionItem(
                            transaction = tx,
                            categoryName = cat?.name ?: uncategorizedLabel,
                            categoryIconKey = cat?.iconKey ?: "category",
                            categoryColorHex = cat?.colorHex,
                            subcategoryName = sub?.name
                        )
                    }

                    val categoryDetail = sheets.selectedCategoryId?.let { catId ->
                        buildCategoryDetailState(
                            categoryId = catId,
                            overview = overview,
                            allItems = transactionItems
                        )
                    }

                    val transactionDetail = sheets.selectedTransactionId?.let { txId ->
                        transactionItems.firstOrNull { it.transaction.id == txId }
                    }

                    val transactionForSplit = sheets.splittingTransactionId?.let { txId ->
                        transactionItems.firstOrNull { it.transaction.id == txId }
                    }

                    DashboardUiState(
                        isLoading = false,
                        monthOffset = offset,
                        overview = overview,
                        categoriesWithSubcategories = categoriesWithSubs,
                        recentTransactions = transactionItems.take(MAX_RECENT_TRANSACTIONS),
                        selectedCategoryDetail = categoryDetail,
                        selectedTransactionForDetail = transactionDetail,
                        selectedTransactionForSplit = transactionForSplit,
                        isAddTransactionSheetVisible = sheets.isAddSheetVisible,
                        isEditProfileSheetVisible = sheets.isEditProfileSheetVisible,
                        keywordNormalizedSet = keywords,
                        userName = settings.userName,
                        userAvatarBadge = settings.userAvatarBadge,
                        hideValues = settings.hideValues,
                        currency = settings.currency
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState(isLoading = true)
        )

    fun previousMonth() {
        monthOffset.update { it - 1 }
        sheetState.update {
            it.copy(
                selectedCategoryId = null,
                selectedTransactionId = null,
                splittingTransactionId = null
            )
        }
    }

    fun nextMonth() {
        monthOffset.update { (it + 1).coerceAtMost(0) }
        sheetState.update {
            it.copy(
                selectedCategoryId = null,
                selectedTransactionId = null,
                splittingTransactionId = null
            )
        }
    }

    fun toggleHideValues() {
        viewModelScope.launch {
            budgetRepository.toggleHideValues()
            widgetUpdater.requestUpdateAll()
        }
    }

    fun openCategoryDetail(categoryId: Long) {
        sheetState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun closeCategoryDetail() {
        sheetState.update { it.copy(selectedCategoryId = null) }
    }

    fun openTransactionDetail(transactionId: Long) {
        sheetState.update {
            it.copy(selectedTransactionId = transactionId, splittingTransactionId = null)
        }
    }

    fun closeTransactionDetail() {
        sheetState.update { it.copy(selectedTransactionId = null) }
    }

    fun openSplitFromEditing() {
        val txId = sheetState.value.selectedTransactionId ?: return
        sheetState.update {
            it.copy(selectedTransactionId = null, splittingTransactionId = txId)
        }
    }

    fun closeSplitSheet() {
        sheetState.update { it.copy(splittingTransactionId = null) }
    }

    fun openAddTransactionSheet() {
        sheetState.update { it.copy(isAddSheetVisible = true) }
    }

    fun closeAddTransactionSheet() {
        sheetState.update { it.copy(isAddSheetVisible = false) }
    }

    fun openEditProfileSheet() {
        sheetState.update { it.copy(isEditProfileSheetVisible = true) }
    }

    fun closeEditProfileSheet() {
        sheetState.update { it.copy(isEditProfileSheetVisible = false) }
    }

    fun suggestKeyword(merchantName: String): String =
        notificationParser.suggestKeyword(merchantName)

    fun isExactKeywordSaved(keyword: String): Boolean {
        val normalized = TextNormalizer.normalize(keyword)
        return normalized.isNotEmpty() && normalized in uiState.value.keywordNormalizedSet
    }

    fun saveProfile(userName: String, avatarBadge: String) {
        viewModelScope.launch {
            budgetRepository.setUserName(userName)
            budgetRepository.setUserAvatarBadge(avatarBadge)
            sheetState.update { it.copy(isEditProfileSheetVisible = false) }
            _events.send(DashboardEvent.ShowSnackbar(UiText.StringResource(R.string.settings_msg_profile_updated)))
        }
    }

    fun addManualTransaction(
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?,
        installmentCount: Int = 1,
        installmentMode: InstallmentAmountMode = InstallmentAmountMode.TOTAL_AMOUNT
    ) {
        if (amountCents <= 0L || merchantName.isBlank()) return

        viewModelScope.launch {
            runCatching {
                val safeInstallments = installmentCount.coerceAtLeast(1)
                if (safeInstallments > 1) {
                    val alertEvent = createInstallmentTransactionsUseCase.createManualInstallments(
                        baseAmountCents = amountCents,
                        amountMode = installmentMode,
                        merchantName = merchantName,
                        categoryId = categoryId,
                        subcategoryId = subcategoryId,
                        totalInstallments = safeInstallments,
                        firstTimestampMillis = timestamp,
                        notes = notes
                    )
                    sheetState.update { it.copy(isAddSheetVisible = false) }
                    alertEvent to safeInstallments
                } else {
                    transactionRepository.addManualTransaction(
                        amountCents = amountCents,
                        merchantName = merchantName,
                        categoryId = categoryId,
                        subcategoryId = subcategoryId,
                        timestamp = timestamp,
                        notes = notes
                    )
                    sheetState.update { it.copy(isAddSheetVisible = false) }

                    val txLocalDate = Instant.ofEpochMilli(timestamp)
                        .atZone(zoneIdProvider())
                        .toLocalDate()
                    evaluateBudgetAlertUseCase(
                        categoryId = categoryId,
                        referenceDate = txLocalDate
                    ) to 1
                }
            }.onSuccess { (alertEvent, count) ->
                widgetUpdater.requestUpdateAll()
                val locale = localeProvider()
                val hideValues = uiState.value.hideValues
                val currency = uiState.value.currency
                val formattedAmount = CurrencyFormatter.formatOrMask(amountCents, hideValues, currency)
                if (count > 1) {
                    alertEvent?.let { notificationHelper.notifyBudgetAlert(it) }
                    val alertSuffix: Any = when (alertEvent?.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 ->
                            UiText.StringResource(R.string.alert_suffix_exceeded, alertEvent.categoryName)
                        BudgetAlertLevel.WARNING_80 ->
                            UiText.StringResource(R.string.alert_suffix_warning, alertEvent.categoryName)
                        else -> ""
                    }
                    _events.send(
                        DashboardEvent.ShowSnackbar(
                            message = UiText.StringResource(
                                R.string.dashboard_msg_installments_saved_simple,
                                count,
                                formattedAmount,
                                alertSuffix
                            ),
                            isWarning = alertEvent?.alertLevel == BudgetAlertLevel.WARNING_80,
                            isCritical = alertEvent?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                        )
                    )
                } else if (alertEvent != null) {
                    notificationHelper.notifyBudgetAlert(alertEvent)
                    val percentFormatted = CurrencyFormatter.formatPercentage(
                        percentage = alertEvent.usagePercent,
                        locale = locale
                    )
                    val message = when (alertEvent.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> UiText.StringResource(
                            R.string.dashboard_msg_tx_saved_exceeded,
                            alertEvent.categoryName,
                            percentFormatted
                        )
                        BudgetAlertLevel.WARNING_80 -> UiText.StringResource(
                            R.string.dashboard_msg_tx_saved_warning,
                            alertEvent.categoryName,
                            percentFormatted
                        )
                        else -> UiText.StringResource(R.string.dashboard_msg_tx_saved_amount, formattedAmount)
                    }
                    _events.send(
                        DashboardEvent.ShowSnackbar(
                            message = message,
                            isWarning = alertEvent.alertLevel == BudgetAlertLevel.WARNING_80,
                            isCritical = alertEvent.alertLevel == BudgetAlertLevel.EXCEEDED_100
                        )
                    )
                } else {
                    _events.send(
                        DashboardEvent.ShowSnackbar(
                            message = UiText.StringResource(R.string.dashboard_msg_tx_saved_amount, formattedAmount)
                        )
                    )
                }
            }.onFailure { error ->
                _events.send(
                    DashboardEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.dashboard_msg_error_save_tx),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun updateTransaction(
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
                sheetState.update { it.copy(selectedTransactionId = null) }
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
                        DashboardEvent.ShowSnackbar(
                            message = message,
                            isWarning = alertEvent.alertLevel == BudgetAlertLevel.WARNING_80,
                            isCritical = alertEvent.alertLevel == BudgetAlertLevel.EXCEEDED_100
                        )
                    )
                } else {
                    _events.send(DashboardEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_tx_updated)))
                }
            }.onFailure { error ->
                _events.send(
                    DashboardEvent.ShowSnackbar(
                        message = error.message?.takeIf { it.isNotBlank() }?.let { UiText.DynamicString(it) }
                            ?: UiText.StringResource(R.string.dashboard_msg_error_update_tx),
                        isCritical = true
                    )
                )
            }
        }
    }

    fun confirmSplit(parts: List<SplitPartInput>) {
        val item = uiState.value.selectedTransactionForSplit ?: return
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
                sheetState.update { it.copy(splittingTransactionId = null) }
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
                    DashboardEvent.ShowSnackbar(
                        message = UiText.StringResource(R.string.dashboard_msg_split_saved, result.partsCount, alertPart),
                        isWarning = firstAlert?.alertLevel == BudgetAlertLevel.WARNING_80,
                        isCritical = firstAlert?.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    )
                )
            }.onFailure { error ->
                _events.send(
                    DashboardEvent.ShowSnackbar(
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
                    DashboardEvent.ShowSnackbar(
                        UiText.StringResource(R.string.dashboard_msg_rule_saved, saved.keyword)
                    )
                )
            } else {
                _events.send(
                    DashboardEvent.ShowSnackbar(
                        message = UiText.StringResource(R.string.dashboard_msg_error_save_rule),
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
            sheetState.update { current ->
                current.copy(
                    selectedTransactionId = current.selectedTransactionId?.takeIf { it != transactionId },
                    splittingTransactionId = current.splittingTransactionId?.takeIf { it != transactionId }
                )
            }
            _events.send(DashboardEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_tx_deleted)))
        }
    }

    fun deleteInstallmentsFrom(installmentGroupId: String, fromInstallmentNumber: Int) {
        viewModelScope.launch {
            transactionRepository.deleteFutureInstallments(
                installmentGroupId = installmentGroupId,
                fromInstallmentNumber = fromInstallmentNumber
            )
            widgetUpdater.requestUpdateAll()
            sheetState.update {
                it.copy(selectedTransactionId = null, splittingTransactionId = null)
            }
            _events.send(DashboardEvent.ShowSnackbar(UiText.StringResource(R.string.dashboard_msg_installments_deleted)))
        }
    }

    private fun buildCategoryDetailState(
        categoryId: Long,
        overview: com.meraki.financas.domain.model.MonthlyBudgetOverview,
        allItems: List<DashboardTransactionItem>
    ): CategoryDetailSheetState? {
        val summary = overview.categories.firstOrNull { it.category.id == categoryId } ?: return null
        val categoryTransactions = allItems.filter { it.transaction.categoryId == categoryId }
        val noSubcategoryLabel = if (AppLanguage.isPortuguese(localeProvider())) {
            "Sem subitem"
        } else {
            "No subcategory"
        }

        val breakdown = categoryTransactions
            .groupBy { it.transaction.subcategoryId to (it.subcategoryName ?: noSubcategoryLabel) }
            .map { (key, items) ->
                SubcategoryBreakdown(
                    subcategoryId = key.first,
                    name = key.second,
                    totalCents = items.sumOf { it.transaction.amountCents },
                    transactionCount = items.size
                )
            }
            .sortedByDescending { it.totalCents }

        return CategoryDetailSheetState(
            summary = summary,
            subcategoriesBreakdown = breakdown,
            transactions = categoryTransactions
        )
    }

    companion object {
        private const val MAX_RECENT_TRANSACTIONS = 6
    }
}
