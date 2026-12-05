package com.meraki.financas.ui.analytics

import com.meraki.financas.domain.model.AnalyticsOverview

enum class BreakdownTab {
    SUBCATEGORIES,
    MERCHANTS
}

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val monthOffset: Int = 0,
    val overview: AnalyticsOverview? = null,
    val selectedHistoryIndex: Int = 5,
    val selectedBreakdownTab: BreakdownTab = BreakdownTab.SUBCATEGORIES,
    val hideValues: Boolean = false
) {
    val canGoNextMonth: Boolean
        get() = monthOffset < 0
}
