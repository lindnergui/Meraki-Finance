package com.meraki.financas.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.usecase.ObserveAnalyticsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val observeAnalyticsUseCase: ObserveAnalyticsUseCase,
    private val budgetRepository: BudgetRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val monthOffset = MutableStateFlow(0)
    private val selectedHistoryIndex = MutableStateFlow(ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1)
    private val selectedBreakdownTab = MutableStateFlow(BreakdownTab.SUBCATEGORIES)

    val uiState: StateFlow<AnalyticsUiState> = monthOffset
        .flatMapLatest { offset ->
            val referenceDate = dateProvider().plusMonths(offset.toLong())
            combine(
                observeAnalyticsUseCase(referenceDate),
                budgetRepository.settingsFlow,
                selectedHistoryIndex,
                selectedBreakdownTab
            ) { overview, settings, historyIndex, tab ->
                val safeIndex = historyIndex.coerceIn(
                    0,
                    (overview.monthlyHistory.size - 1).coerceAtLeast(0)
                )
                AnalyticsUiState(
                    isLoading = false,
                    monthOffset = offset,
                    overview = overview,
                    selectedHistoryIndex = safeIndex,
                    selectedBreakdownTab = tab,
                    hideValues = settings.hideValues
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState(isLoading = true)
        )

    fun previousMonth() {
        monthOffset.update { it - 1 }
        selectedHistoryIndex.value = ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1
    }

    fun nextMonth() {
        monthOffset.update { (it + 1).coerceAtMost(0) }
        selectedHistoryIndex.value = ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1
    }

    fun selectHistoryIndex(index: Int) {
        selectedHistoryIndex.value = index
    }

    fun selectBreakdownTab(tab: BreakdownTab) {
        selectedBreakdownTab.value = tab
    }
}
