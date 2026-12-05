package com.meraki.financas.ui.analytics

import com.meraki.financas.domain.model.AnalyticsOverview
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.ui.util.UiText

enum class BreakdownTab {
    SUBCATEGORIES,
    MERCHANTS
}

sealed interface AnalyticsEvent {
    data class ShowSnackbar(
        val message: UiText,
        val isError: Boolean = false
    ) : AnalyticsEvent
}

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val monthOffset: Int = 0,
    val overview: AnalyticsOverview? = null,
    val selectedHistoryIndex: Int = 5,
    val selectedBreakdownTab: BreakdownTab = BreakdownTab.SUBCATEGORIES,
    val hideValues: Boolean = false,
    val currency: SupportedCurrency = SupportedCurrency.BRL,
    val isExportingPdf: Boolean = false
) {
    val canGoNextMonth: Boolean
        get() = monthOffset < 0
}
