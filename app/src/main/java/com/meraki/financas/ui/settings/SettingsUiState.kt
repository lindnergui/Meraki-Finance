package com.meraki.financas.ui.settings

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.util.CurrencyFormatter

enum class SettingsSheet {
    EDIT_PROFILE,
    EDIT_INCOME,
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
    val recurringExpenses: List<RecurringExpenseEntity> = emptyList(),
    val diagnosticEvents: List<NotificationDiagnosticEvent> = emptyList(),
    val isNotificationAccessGranted: Boolean = false,
    val isPostNotificationsGranted: Boolean = true,
    val activeSheet: SettingsSheet? = null,
    val pendingRestoreJson: String? = null,
    val pendingEncryptedRestoreRaw: String? = null,
    val encryptedRestoreError: String? = null,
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

    val monitoredAppsSummary: String
        get() {
            val activeBanks = SupportedBankCatalog.ALL.count { bank ->
                bank.packages.any { it in settings.monitoredPackages }
            }
            val customCount = settings.customMonitoredPackages.size
            return if (customCount > 0) {
                "$activeBanks banco(s) · +$customCount pacote(s) adicionais"
            } else {
                "$activeBanks banco(s) e carteira(s) ativos"
            }
        }

    fun recurringSummary(hideValues: Boolean): String {
        val active = recurringExpenses.filter { it.isActive }
        if (recurringExpenses.isEmpty()) return "Nenhuma cadastrada"
        val total = CurrencyFormatter.formatOrMask(active.sumOf { it.amountCents }, hideValues)
        return "${active.size} ativa(s) · $total / ciclo"
    }

    companion object {
        val WARNING_THRESHOLD_OPTIONS = listOf(70, 75, 80, 85, 90)
    }
}
