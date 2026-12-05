package com.meraki.financas.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.usecase.GenerateDueRecurringExpensesUseCase
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RootUiState(
    val isLoading: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val pendingCount: Int = 0,
    val userName: String = "",
    val biometricLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 0,
    val blockScreenshots: Boolean = false
)

class RootViewModel(
    budgetRepository: BudgetRepository,
    transactionRepository: TransactionRepository,
    private val generateDueRecurringExpensesUseCase: GenerateDueRecurringExpensesUseCase,
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater()
) : ViewModel() {

    init {
        viewModelScope.launch {
            if (generateDueRecurringExpensesUseCase() > 0) {
                widgetUpdater.requestUpdateAll()
            }
        }
    }

    fun syncRecurringExpenses() {
        viewModelScope.launch {
            if (generateDueRecurringExpensesUseCase() > 0) {
                widgetUpdater.requestUpdateAll()
            }
        }
    }

    val uiState: StateFlow<RootUiState> = combine(
        budgetRepository.settingsFlow,
        transactionRepository.observePendingCount()
    ) { settings, pendingCount ->
        RootUiState(
            isLoading = false,
            onboardingCompleted = settings.onboardingCompleted,
            pendingCount = pendingCount,
            userName = settings.userName,
            biometricLockEnabled = settings.biometricLockEnabled,
            lockTimeoutSeconds = settings.lockTimeoutSeconds,
            blockScreenshots = settings.blockScreenshots
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RootUiState(isLoading = true)
    )
}
