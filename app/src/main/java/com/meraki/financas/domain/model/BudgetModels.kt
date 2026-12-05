package com.meraki.financas.domain.model

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.CyclePaceInfo

data class CategoryBudgetSummary(
    val category: CategoryEntity,
    val allocatedCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val usageRatio: Float,
    val usagePercent: Double,
    val alertLevel: BudgetAlertLevel
)

data class MonthlyBudgetOverview(
    val period: BillingCyclePeriod,
    val totalIncomeCents: Long,
    val totalSpentCents: Long,
    val remainingCents: Long,
    val overallUsagePercent: Double,
    val categories: List<CategoryBudgetSummary>,
    val pendingCount: Int,
    val cyclePace: CyclePaceInfo = CyclePaceInfo(
        isCurrentCycle = false,
        daysElapsed = 0,
        totalDays = 30,
        daysRemaining = 0,
        elapsedRatio = 0f,
        elapsedPercent = 0
    ),
    val suggestedDailyExpenseCents: Long? = null,
    val currency: SupportedCurrency = SupportedCurrency.BRL
)

data class BudgetAlertEvent(
    val cycleKey: String,
    val categoryId: Long,
    val categoryName: String,
    val alertLevel: BudgetAlertLevel,
    val spentCents: Long,
    val allocatedCents: Long,
    val usagePercent: Double,
    val currency: SupportedCurrency = SupportedCurrency.BRL
)
