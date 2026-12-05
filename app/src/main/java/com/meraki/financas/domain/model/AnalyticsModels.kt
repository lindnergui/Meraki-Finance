package com.meraki.financas.domain.model

import com.meraki.financas.domain.util.BillingCyclePeriod

data class MonthlyHistoryPoint(
    val period: BillingCyclePeriod,
    val shortLabel: String,
    val spentCents: Long,
    val budgetedCents: Long,
    val isSelected: Boolean
)

data class SubcategorySpendItem(
    val subcategoryId: Long?,
    val subcategoryName: String,
    val categoryName: String,
    val categoryIconKey: String,
    val spentCents: Long,
    val sharePercent: Double
)

data class MerchantSpendItem(
    val merchantName: String,
    val spentCents: Long,
    val transactionCount: Int,
    val sharePercent: Double
)

data class FutureInstallmentMonth(
    val period: BillingCyclePeriod,
    val shortLabel: String,
    val installmentsCount: Int,
    val totalCents: Long
)

data class AnalyticsOverview(
    val monthlyOverview: MonthlyBudgetOverview,
    val monthlyHistory: List<MonthlyHistoryPoint>,
    val topSubcategories: List<SubcategorySpendItem>,
    val topMerchants: List<MerchantSpendItem>,
    val futureInstallments: List<FutureInstallmentMonth> = emptyList()
)
