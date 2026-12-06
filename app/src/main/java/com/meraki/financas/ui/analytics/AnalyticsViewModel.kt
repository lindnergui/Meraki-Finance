package com.meraki.financas.ui.analytics

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.report.MonthlyPdfReportGenerator
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.usecase.BuildMonthlyPdfReportDataUseCase
import com.meraki.financas.domain.usecase.ObserveAnalyticsUseCase
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.ui.util.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val observeAnalyticsUseCase: ObserveAnalyticsUseCase,
    private val budgetRepository: BudgetRepository,
    private val buildMonthlyPdfReportDataUseCase: BuildMonthlyPdfReportDataUseCase,
    private val monthlyPdfReportGenerator: MonthlyPdfReportGenerator,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val currentDateProvider: CurrentDateProvider = CurrentDateProvider(),
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val monthOffset = MutableStateFlow(0)
    private val selectedHistoryIndex = MutableStateFlow(ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1)
    private val selectedBreakdownTab = MutableStateFlow(BreakdownTab.SUBCATEGORIES)
    private val isExportingPdf = MutableStateFlow(false)

    private val _events = Channel<AnalyticsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<AnalyticsUiState> = monthOffset
        .flatMapLatest { offset ->
            combine(
                observeAnalyticsUseCase.observeForOffset(offset),
                budgetRepository.settingsFlow,
                selectedHistoryIndex,
                selectedBreakdownTab,
                isExportingPdf
            ) { overview, settings, historyIndex, tab, exportingPdf ->
                val safeIndex = historyIndex.coerceIn(
                    0,
                    (overview.monthlyHistory.size - 1).coerceAtLeast(0)
                )
                AnalyticsUiState(
                    isLoading = false,
                    monthOffset = offset,
                    overview = overview,
                    selectedHistoryIndex = safeIndex,
                    selectedBreakdownTab = tab,
                    hideValues = settings.hideValues,
                    currency = settings.currency,
                    isExportingPdf = exportingPdf
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState(isLoading = true)
        )

    fun previousMonth() {
        monthOffset.update { it - 1 }
        selectedHistoryIndex.value = ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1
    }

    fun nextMonth() {
        monthOffset.update { (it + 1).coerceAtMost(0) }
        selectedHistoryIndex.value = ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1
    }

    fun selectHistoryIndex(index: Int) {
        selectedHistoryIndex.value = index
    }

    fun selectBreakdownTab(tab: BreakdownTab) {
        selectedBreakdownTab.value = tab
    }

    private class PdfDestinationOpenException : IllegalStateException()

    fun suggestedPdfFileName(): String {
        val prefix = if (AppLanguage.isPortuguese(localeProvider())) {
            "meraki-finance-relatorio"
        } else {
            "meraki-finance-report"
        }
        val currentKey = uiState.value.overview?.monthlyOverview?.period?.cycleKey
        if (!currentKey.isNullOrBlank()) {
            return "$prefix-$currentKey.pdf"
        }
        val ref = currentDateProvider.today().plusMonths(monthOffset.value.toLong())
        return "$prefix-%04d-%02d.pdf".format(Locale.US, ref.year, ref.monthValue)
    }

    fun exportSelectedCyclePdfToUri(uri: Uri, contentResolver: ContentResolver) {
        if (isExportingPdf.value) return
        viewModelScope.launch {
            isExportingPdf.value = true
            runCatching {
                val reportData = withContext(Dispatchers.IO) {
                    buildMonthlyPdfReportDataUseCase.invokeForOffset(monthOffset.value)
                }
                withContext(Dispatchers.IO) {
                    val stream = contentResolver.openOutputStream(uri)
                        ?: throw PdfDestinationOpenException()
                    stream.use { output ->
                        monthlyPdfReportGenerator.generate(reportData, output)
                    }
                }
            }.onSuccess {
                isExportingPdf.value = false
                _events.send(
                    AnalyticsEvent.ShowSnackbar(
                        UiText.StringResource(R.string.analytics_pdf_exported)
                    )
                )
            }.onFailure { error ->
                isExportingPdf.value = false
                val errMsg = error.message
                val msg = when {
                    error is PdfDestinationOpenException ->
                        UiText.StringResource(R.string.analytics_pdf_open_error)
                    !errMsg.isNullOrBlank() ->
                        UiText.DynamicString(errMsg)
                    else ->
                        UiText.StringResource(R.string.analytics_pdf_export_error)
                }
                _events.send(AnalyticsEvent.ShowSnackbar(message = msg, isError = true))
            }
        }
    }
}
