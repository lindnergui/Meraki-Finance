package com.meraki.financas.ui.onboarding

import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.BankCategory
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetTemplates
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.ui.util.UiText
import java.time.LocalDate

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
    val id: String,
    val displayName: String,
    val packageSummary: String,
    val category: BankCategory,
    val packages: Set<String>
) {
    val primaryPackage: String
        get() = packages.firstOrNull().orEmpty()
}

data class OnboardingUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val currentStep: Int = 0,
    val userName: String = "",
    val incomeDrafts: List<IncomeDraft> = listOf(
        IncomeDraft(localId = 1, name = "Salário", amountCents = 0L)
    ),
    val currency: SupportedCurrency = SupportedCurrency.BRL,
    val billingCycleStartDay: Int = BudgetPreferences.DEFAULT_BILLING_CYCLE_START_DAY,
    val billingCycleMode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
    val billingCycleBusinessDay: Int = BudgetPreferences.DEFAULT_BILLING_CYCLE_BUSINESS_DAY,
    val currentDate: LocalDate = LocalDate.now(),
    val selectedTemplateId: String = BudgetTemplates.MERAKI_DEFAULT.id,
    val hasCustomTemplateSelected: Boolean = false,
    val categoryDrafts: List<CategoryAllocationDraft> = emptyList(),
    val monitoredPackages: Set<String> = BudgetPreferences.DEFAULT_MONITORED_PACKAGES,
    val isNotificationAccessGranted: Boolean = false,
    val errorMessage: UiText? = null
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
        val BANK_OPTIONS: List<MonitoredBankOption> = SupportedBankCatalog.ALL.map { bank ->
            val firstPkg = bank.packages.firstOrNull().orEmpty()
            val packageDetail = if (bank.packages.size <= 1) {
                firstPkg
            } else {
                "$firstPkg (+${bank.packages.size - 1})"
            }
            MonitoredBankOption(
                id = bank.id,
                displayName = bank.displayName,
                packageSummary = packageDetail,
                category = bank.category,
                packages = bank.packages
            )
        }
    }
}
