package com.meraki.financas.ui.widget

import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.util.CurrentDateProvider
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext

data class MerakiWidgetCategoryItem(
    val id: Long,
    val name: String,
    val spentCents: Long,
    val allocatedCents: Long,
    val usageRatio: Float,
    val alertLevel: BudgetAlertLevel,
    val type: CategoryType
)

data class MerakiWidgetState(
    val isConfigured: Boolean = false,
    val cycleLabel: String = "",
    val totalIncomeCents: Long = 0L,
    val totalSpentCents: Long = 0L,
    val remainingCents: Long = 0L,
    val overallUsagePercent: Double = 0.0,
    val pendingCount: Int = 0,
    val hideValues: Boolean = false,
    val currency: SupportedCurrency = SupportedCurrency.BRL,
    val categories: List<MerakiWidgetCategoryItem> = emptyList()
)

/**
 * Resolve o estado atual do ciclo financeiro para exibição nos AppWidgets Jetpack Glance.
 */
class WidgetDataProvider(
    private val budgetRepository: BudgetRepository,
    private val observeMonthlyBudgetUseCase: ObserveMonthlyBudgetUseCase,
    private val currentDateProvider: CurrentDateProvider = CurrentDateProvider()
) {
    suspend fun loadSnapshot(): MerakiWidgetState {
        currentDateProvider.refreshIfNeeded()
        val settings = budgetRepository.getSettingsSnapshot()
        if (!settings.onboardingCompleted) {
            return MerakiWidgetState(
                isConfigured = false,
                hideValues = settings.hideValues,
                currency = settings.currency
            )
        }

        val overview = observeMonthlyBudgetUseCase.observeForOffset(monthOffset = 0).first()
        val topCategories = overview.categories.take(MAX_WIDGET_CATEGORIES).map { summary ->
            MerakiWidgetCategoryItem(
                id = summary.category.id,
                name = summary.category.name,
                spentCents = summary.spentCents,
                allocatedCents = summary.allocatedCents,
                usageRatio = if (summary.usageRatio.isFinite()) {
                    summary.usageRatio.coerceIn(0f, 1f)
                } else {
                    0f
                },
                alertLevel = summary.alertLevel,
                type = summary.category.type
            )
        }

        return MerakiWidgetState(
            isConfigured = true,
            cycleLabel = overview.period.label,
            totalIncomeCents = overview.totalIncomeCents,
            totalSpentCents = overview.totalSpentCents,
            remainingCents = overview.remainingCents,
            overallUsagePercent = overview.overallUsagePercent,
            pendingCount = overview.pendingCount,
            hideValues = settings.hideValues,
            currency = settings.currency,
            categories = topCategories
        )
    }

    companion object {
        private const val MAX_WIDGET_CATEGORIES = 4

        fun resolveOrNull(): WidgetDataProvider? =
            runCatching { GlobalContext.getOrNull()?.get<WidgetDataProvider>() }.getOrNull()
    }
}
