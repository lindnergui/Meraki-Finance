package com.meraki.financas.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class RootUiState(
    val isLoading: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val pendingCount: Int = 0
)

class RootViewModel(
    budgetRepository: BudgetRepository,
    transactionRepository: TransactionRepository
) : ViewModel() {

    val uiState: StateFlow<RootUiState> = combine(
        budgetRepository.onboardingCompleted,
        transactionRepository.observePendingCount()
    ) { onboardingCompleted, pendingCount ->
        RootUiState(
            isLoading = false,
            onboardingCompleted = onboardingCompleted,
            pendingCount = pendingCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RootUiState(isLoading = true)
    )
}
