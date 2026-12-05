package com.meraki.financas.ui.settings

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.preferences.BudgetSettings

enum class SettingsSheet {
    EDIT_PROFILE,
    EDIT_INCOME,
    EDIT_PERCENTAGES,
    MANAGE_KEYWORDS,
    SIMULATE_NOTIFICATION
}

data class KeywordRuleItem(
    val rule: KeywordRuleEntity,
    val categoryName: String,
    val subcategoryName: String?
)

sealed interface SettingsEvent {
    data class ShowSnackbar(
        val message: String,
        val isError: Boolean = false
    ) : SettingsEvent
}

data class SettingsUiState(
    val isLoading: Boolean = true,
    val incomeSources: List<IncomeSourceEntity> = emptyList(),
    val totalIncomeCents: Long = 0L,
    val categoriesWithSubcategories: List<CategoryWithSubcategories> = emptyList(),
    val settings: BudgetSettings = BudgetSettings(),
    val keywordRules: List<KeywordRuleItem> = emptyList(),
    val isNotificationAccessGranted: Boolean = false,
    val isPostNotificationsGranted: Boolean = true,
    val activeSheet: SettingsSheet? = null,
    val pendingRestoreJson: String? = null,
    val isBusyBackup: Boolean = false
) {
    val percentagesSummary: String
        get() = categoriesWithSubcategories.joinToString(" · ") { "${it.category.percentage}%" }

    val categoriesSummary: String
        get() {
            val catCount = categoriesWithSubcategories.size
            val subCount = categoriesWithSubcategories.sumOf { it.subcategories.size }
            return "$catCount categorias · $subCount subcategorias"
        }

    companion object {
        val WARNING_THRESHOLD_OPTIONS = listOf(70, 75, 80, 85, 90)
    }
}
