package com.meraki.financas.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.service.MerakiNotificationHelper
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

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val observeMonthlyBudgetUseCase: ObserveMonthlyBudgetUseCase,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val notificationHelper: MerakiNotificationHelper,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : ViewModel() {

    private val monthOffset = MutableStateFlow(0)
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val selectedTransactionId = MutableStateFlow<Long?>(null)
    private val isAddSheetVisible = MutableStateFlow(false)

    private val _events = Channel<DashboardEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<DashboardUiState> = monthOffset
        .flatMapLatest { offset ->
            val referenceDate = dateProvider().plusMonths(offset.toLong())
            observeMonthlyBudgetUseCase(referenceDate).flatMapLatest { overview ->
                combine(
                    budgetRepository.observeCategoriesWithSubcategories(),
                    transactionRepository.observeConfirmedInPeriod(
                        startMillis = overview.period.startMillis,
                        endMillis = overview.period.endMillis
                    ),
                    selectedCategoryId,
                    selectedTransactionId,
                    isAddSheetVisible
                ) { categoriesWithSubs, confirmedTransactions, openCategoryId, openTxId, addVisible ->
                    val categoryMap = categoriesWithSubs.associateBy { it.category.id }
                    val subcategoryMap = categoriesWithSubs
                        .flatMap { it.subcategories }
                        .associateBy { it.id }

                    val transactionItems = confirmedTransactions.map { tx ->
                        val cat = tx.categoryId?.let { categoryMap[it]?.category }
                        val sub = tx.subcategoryId?.let { subcategoryMap[it] }
                        DashboardTransactionItem(
                            transaction = tx,
                            categoryName = cat?.name ?: "Sem categoria",
                            categoryIconKey = cat?.iconKey ?: "",
                            subcategoryName = sub?.name
                        )
                    }

                    val categoryDetail = openCategoryId?.let { catId ->
                        buildCategoryDetailState(
                            categoryId = catId,
                            overview = overview,
                            allItems = transactionItems
                        )
                    }

                    val transactionDetail = openTxId?.let { txId ->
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
                        isAddTransactionSheetVisible = addVisible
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
        selectedCategoryId.value = null
        selectedTransactionId.value = null
    }

    fun nextMonth() {
        monthOffset.update { (it + 1).coerceAtMost(0) }
        selectedCategoryId.value = null
        selectedTransactionId.value = null
    }

    fun openCategoryDetail(categoryId: Long) {
        selectedCategoryId.value = categoryId
    }

    fun closeCategoryDetail() {
        selectedCategoryId.value = null
    }

    fun openTransactionDetail(transactionId: Long) {
        selectedTransactionId.value = transactionId
    }

    fun closeTransactionDetail() {
        selectedTransactionId.value = null
    }

    fun openAddTransactionSheet() {
        isAddSheetVisible.value = true
    }

    fun closeAddTransactionSheet() {
        isAddSheetVisible.value = false
    }

    fun addManualTransaction(
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?
    ) {
        if (amountCents <= 0L || merchantName.isBlank()) return

        viewModelScope.launch {
            runCatching {
                transactionRepository.addManualTransaction(
                    amountCents = amountCents,
                    merchantName = merchantName,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    timestamp = timestamp,
                    notes = notes
                )
                isAddSheetVisible.value = false

                val txLocalDate = Instant.ofEpochMilli(timestamp)
                    .atZone(zoneIdProvider())
                    .toLocalDate()
                evaluateBudgetAlertUseCase(
                    categoryId = categoryId,
                    referenceDate = txLocalDate
                )
            }.onSuccess { alertEvent ->
                if (alertEvent != null) {
                    notificationHelper.notifyBudgetAlert(alertEvent)
                    val percentFormatted = CurrencyFormatter.formatPercentage(alertEvent.usagePercent)
                    val message = when (alertEvent.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 ->
                            "Teto atingido: ${alertEvent.categoryName} chegou a $percentFormatted!"
                        BudgetAlertLevel.WARNING_80 ->
                            "Atenção: ${alertEvent.categoryName} atingiu $percentFormatted do teto."
                        else ->
                            "Lançamento salvo em ${CurrencyFormatter.formatCents(amountCents)}"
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
                            message = "Lançamento salvo: ${CurrencyFormatter.formatCents(amountCents)}"
                        )
                    )
                }
            }.onFailure { error ->
                _events.send(
                    DashboardEvent.ShowSnackbar(
                        message = error.message ?: "Erro ao salvar lançamento.",
                        isCritical = true
                    )
                )
            }
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.deleteById(transactionId)
            if (selectedTransactionId.value == transactionId) {
                selectedTransactionId.value = null
            }
            _events.send(DashboardEvent.ShowSnackbar("Lançamento excluído."))
        }
    }

    private fun buildCategoryDetailState(
        categoryId: Long,
        overview: com.meraki.financas.domain.model.MonthlyBudgetOverview,
        allItems: List<DashboardTransactionItem>
    ): CategoryDetailSheetState? {
        val summary = overview.categories.firstOrNull { it.category.id == categoryId } ?: return null
        val categoryTransactions = allItems.filter { it.transaction.categoryId == categoryId }

        val breakdown = categoryTransactions
            .groupBy { it.transaction.subcategoryId to (it.subcategoryName ?: "Sem subitem") }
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
