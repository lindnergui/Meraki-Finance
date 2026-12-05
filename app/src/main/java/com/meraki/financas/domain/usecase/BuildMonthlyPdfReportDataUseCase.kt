package com.meraki.financas.domain.usecase

import com.meraki.financas.data.report.MonthlyPdfReportData
import com.meraki.financas.data.report.MonthlyPdfReportDataBuilder
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.AnalyticsOverview
import com.meraki.financas.domain.util.CurrentDateProvider
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class BuildMonthlyPdfReportDataUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val observeAnalyticsUseCase: ObserveAnalyticsUseCase,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val dateTimeProvider: () -> LocalDateTime = { LocalDateTime.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val currentDateProvider: CurrentDateProvider? = null,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    suspend operator fun invoke(
        referenceDate: LocalDate = currentDateProvider?.today() ?: dateProvider()
    ): MonthlyPdfReportData {
        val analytics = observeAnalyticsUseCase(referenceDate).first()
        return buildFromAnalytics(analytics)
    }

    suspend fun invokeForOffset(monthOffset: Int): MonthlyPdfReportData {
        val analytics = observeAnalyticsUseCase.observeForOffset(monthOffset).first()
        return buildFromAnalytics(analytics)
    }

    private suspend fun buildFromAnalytics(analytics: AnalyticsOverview): MonthlyPdfReportData {
        val settings = budgetRepository.getSettingsSnapshot()
        val overview = analytics.monthlyOverview
        val categoriesWithSubcategories = budgetRepository.observeCategoriesWithSubcategories().first()
        val transactions = transactionRepository.getConfirmedInPeriod(
            startMillis = overview.period.startMillis,
            endMillis = overview.period.endMillis
        )

        return MonthlyPdfReportDataBuilder.build(
            userName = settings.userName,
            overview = overview,
            categoriesWithSubcategories = categoriesWithSubcategories,
            transactions = transactions,
            topSubcategories = analytics.topSubcategories,
            generatedAt = dateTimeProvider(),
            zoneId = zoneIdProvider(),
            locale = localeProvider()
        )
    }
}
