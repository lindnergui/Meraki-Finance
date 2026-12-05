package com.meraki.financas.ui.onboarding

import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.BudgetTemplates
import com.meraki.financas.domain.model.CategoryType

data class IncomeDraft(
    val localId: Int,
    val name: String,
    val amountCents: Long
)

data class CategoryAllocationDraft(
    val categoryId: Long,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val percentage: Int,
    val colorHex: String? = null
)

data class MonitoredBankOption(
    val packageName: String,
    val displayName: String,
    val subtitle: String,
    val isOptional: Boolean = false
)

data class OnboardingUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val currentStep: Int = 0,
    val userName: String = "",
    val incomeDrafts: List<IncomeDraft> = listOf(
        IncomeDraft(localId = 1, name = "Salário", amountCents = 0L)
    ),
    val billingCycleStartDay: Int = BudgetPreferences.DEFAULT_BILLING_CYCLE_START_DAY,
    val selectedTemplateId: String = BudgetTemplates.MERAKI_DEFAULT.id,
    val hasCustomTemplateSelected: Boolean = false,
    val categoryDrafts: List<CategoryAllocationDraft> = emptyList(),
    val monitoredPackages: Set<String> = BudgetPreferences.DEFAULT_MONITORED_PACKAGES,
    val isNotificationAccessGranted: Boolean = false,
    val errorMessage: String? = null
) {
    val totalIncomeCents: Long
        get() = incomeDrafts.sumOf { it.amountCents.coerceAtLeast(0L) }

    val canProceedStep1: Boolean
        get() = totalIncomeCents > 0L

    val totalPercentage: Int
        get() = categoryDrafts.sumOf { it.percentage }

    val percentageDelta: Int
        get() = 100 - totalPercentage

    val canProceedStep2: Boolean
        get() = categoryDrafts.isNotEmpty() && totalPercentage == 100

    companion object {
        val BANK_OPTIONS: List<MonitoredBankOption> = listOf(
            MonitoredBankOption(
                packageName = "com.nu.production",
                displayName = "Nubank",
                subtitle = "Compras no crédito, débito e Pix"
            ),
            MonitoredBankOption(
                packageName = "com.itau",
                displayName = "Itaú",
                subtitle = "Conta corrente e movimentações"
            ),
            MonitoredBankOption(
                packageName = "com.itaucard.activity",
                displayName = "Itaú Cartões",
                subtitle = "Notificações de cartão de crédito"
            ),
            MonitoredBankOption(
                packageName = "com.itau.pers",
                displayName = "Itaú Personnalité",
                subtitle = "Conta e cartões Personnalité"
            ),
            MonitoredBankOption(
                packageName = BudgetPreferences.GOOGLE_WALLET_PACKAGE,
                displayName = "Google Wallet",
                subtitle = "Opcional • Pagamentos por aproximação",
                isOptional = true
            )
        )
    }
}
