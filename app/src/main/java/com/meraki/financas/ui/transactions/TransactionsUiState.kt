package com.meraki.financas.ui.transactions

import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.EnrichedTransaction
import com.meraki.financas.domain.usecase.TransactionPeriodFilter
import com.meraki.financas.domain.usecase.TransactionSearchFilter
import com.meraki.financas.domain.usecase.TransactionSearchResult
import com.meraki.financas.domain.usecase.TransactionSortOrder
import com.meraki.financas.ui.util.UiText

sealed interface TransactionsEvent {
    data class ShowSnackbar(
        val message: UiText,
        val isWarning: Boolean = false,
        val isCritical: Boolean = false
    ) : TransactionsEvent
}

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val filter: TransactionSearchFilter = TransactionSearchFilter(),
    val result: TransactionSearchResult? = null,
    val hideValues: Boolean = false,
    val currency: SupportedCurrency = SupportedCurrency.BRL,
    val keywordNormalizedSet: Set<String> = emptySet(),
    val selectedForEdit: EnrichedTransaction? = null,
    val selectedForSplit: EnrichedTransaction? = null
) {
    val hasActiveFilters: Boolean
        get() = filter.query.isNotBlank() ||
            filter.period != TransactionPeriodFilter.CURRENT_CYCLE ||
            filter.categoryId != null ||
            filter.origin.name != "ALL" ||
            filter.sortOrder != TransactionSortOrder.NEWEST_FIRST
}
