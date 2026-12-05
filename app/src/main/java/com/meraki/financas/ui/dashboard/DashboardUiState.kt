package com.meraki.financas.ui.dashboard

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.ui.util.UiText

data class SubcategoryBreakdown(
    val subcategoryId: Long?,
    val name: String,
    val totalCents: Long,
    val transactionCount: Int
)

data class DashboardTransactionItem(
    val transaction: TransactionEntity,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorHex: String? = null,
    val subcategoryName: String?
)

data class CategoryDetailSheetState(
    val summary: CategoryBudgetSummary,
    val subcategoriesBreakdown: List<SubcategoryBreakdown>,
    val transactions: List<DashboardTransactionItem>
)

sealed interface DashboardEvent {
    data class ShowSnackbar(
        val message: UiText,
        val isWarning: Boolean = false,
        val isCritical: Boolean = false
    ) : DashboardEvent
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val monthOffset: Int = 0,
    val overview: MonthlyBudgetOverview? = null,
    val categoriesWithSubcategories: List<CategoryWithSubcategories> = emptyList(),
    val recentTransactions: List<DashboardTransactionItem> = emptyList(),
    val selectedCategoryDetail: CategoryDetailSheetState? = null,
    val selectedTransactionForDetail: DashboardTransactionItem? = null,
    val selectedTransactionForSplit: DashboardTransactionItem? = null,
    val isAddTransactionSheetVisible: Boolean = false,
    val isEditProfileSheetVisible: Boolean = false,
    val keywordNormalizedSet: Set<String> = emptySet(),
    val userName: String = "",
    val userAvatarBadge: String = BudgetPreferences.AVATAR_BADGE_INITIALS,
    val hideValues: Boolean = false,
    val currency: SupportedCurrency = SupportedCurrency.BRL
) {
    val canGoNextMonth: Boolean
        get() = monthOffset < 0
}
