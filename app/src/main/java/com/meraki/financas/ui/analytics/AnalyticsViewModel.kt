package com.meraki.financas.ui.analytics

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.report.MonthlyPdfReportGenerator
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.usecase.BuildMonthlyPdfReportDataUseCase
import com.meraki.financas.domain.usecase.ObserveAnalyticsUseCase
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
    private val dateProvider: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val monthOffset = MutableStateFlow(0)
    private val selectedHistoryIndex = MutableStateFlow(ObserveAnalyticsUseCase.HISTORY_MONTHS_COUNT - 1)
    private val selectedBreakdownTab = MutableStateFlow(BreakdownTab.SUBCATEGORIES)
    private val isExportingPdf = MutableStateFlow(false)

    private val _events = Channel<AnalyticsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<AnalyticsUiState> = monthOffset
        .flatMapLatest { offset ->
            val referenceDate = dateProvider().plusMonths(offset.toLong())
            combine(
                observeAnalyticsUseCase(referenceDate),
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

    fun suggestedPdfFileName(): String {
        val currentKey = uiState.value.overview?.monthlyOverview?.period?.cycleKey
        if (!currentKey.isNullOrBlank()) {
            return "meraki-finance-relatorio-$currentKey.pdf"
        }
        val ref = dateProvider().plusMonths(monthOffset.value.toLong())
        return "meraki-finance-relatorio-%04d-%02d.pdf".format(Locale.US, ref.year, ref.monthValue)
    }

    fun exportSelectedCyclePdfToUri(uri: Uri, contentResolver: ContentResolver) {
        if (isExportingPdf.value) return
        viewModelScope.launch {
            isExportingPdf.value = true
            runCatching {
                val referenceDate = dateProvider().plusMonths(monthOffset.value.toLong())
                val reportData = withContext(Dispatchers.IO) {
                    buildMonthlyPdfReportDataUseCase(referenceDate)
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        monthlyPdfReportGenerator.generate(reportData, stream)
                    } ?: error("Não foi possível abrir o arquivo PDF de destino.")
                }
            }.onSuccess {
                isExportingPdf.value = false
                _events.send(AnalyticsEvent.ShowSnackbar("Relatório PDF exportado com sucesso."))
            }.onFailure { error ->
                isExportingPdf.value = false
                _events.send(
                    AnalyticsEvent.ShowSnackbar(
                        message = error.message ?: "Erro ao exportar relatório PDF.",
                        isError = true
                    )
                )
            }
        }
    }
}
