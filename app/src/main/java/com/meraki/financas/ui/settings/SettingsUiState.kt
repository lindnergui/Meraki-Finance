package com.meraki.financas.ui.settings

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.ui.util.UiText
import java.time.LocalDate

enum class SettingsSheet {
    EDIT_PROFILE,
    EDIT_INCOME,
    SELECT_CURRENCY,
    EDIT_PERCENTAGES,
    MANAGE_KEYWORDS,
    MANAGE_MONITORED_APPS,
    MANAGE_RECURRING_EXPENSES,
    NOTIFICATION_DIAGNOSTICS,
    SIMULATE_NOTIFICATION,
    EXPORT_BACKUP_CHOOSER,
    EXPORT_ENCRYPTED_PASSWORD,
    RESTORE_ENCRYPTED_PASSWORD
}

data class KeywordRuleItem(
    val rule: KeywordRuleEntity,
    val categoryName: String,
    val subcategoryName: String?
)

sealed interface SettingsEvent {
    data class ShowSnackbar(
        val message: UiText,
        val isError: Boolean = false
    ) : SettingsEvent
}

data class SettingsUiState(
    val isLoading: Boolean = true,
    val incomeSources: List<IncomeSourceEntity> = emptyList(),
    val totalIncomeCents: Long = 0L,
    val categoriesWithSubcategories: List<CategoryWithSubcategories> = emptyList(),
    val settings: BudgetSettings = BudgetSettings(),
    val currentDate: LocalDate = LocalDate.now(),
    val keywordRules: List<KeywordRuleItem> = emptyList(),
    val recurringExpenses: List<RecurringExpenseEntity> = emptyList(),
    val diagnosticEvents: List<NotificationDiagnosticEvent> = emptyList(),
    val isNotificationAccessGranted: Boolean = false,
    val isPostNotificationsGranted: Boolean = true,
    val activeSheet: SettingsSheet? = null,
    val pendingRestoreJson: String? = null,
    val pendingEncryptedRestoreRaw: String? = null,
    val encryptedRestoreError: UiText? = null,
    val isBusyBackup: Boolean = false,
    val lastCrashLog: String? = null
) {
    val percentagesSummary: String
        get() = categoriesWithSubcategories.joinToString(" · ") { "${it.category.percentage}%" }

    val categoriesCount: Int
        get() = categoriesWithSubcategories.size

    val subcategoriesCount: Int
        get() = categoriesWithSubcategories.sumOf { it.subcategories.size }

    val activeBanksCount: Int
        get() = SupportedBankCatalog.ALL.count { bank ->
            bank.packages.any { it in settings.monitoredPackages }
        }

    val customPackagesCount: Int
        get() = settings.customMonitoredPackages.size

    val activeRecurringExpenses: List<RecurringExpenseEntity>
        get() = recurringExpenses.filter { it.isActive }

    companion object {
        val WARNING_THRESHOLD_OPTIONS = listOf(70, 75, 80, 85, 90)
    }
}
