package com.meraki.financas.domain.usecase

import com.meraki.financas.data.report.MonthlyPdfReportData
import com.meraki.financas.data.report.MonthlyPdfReportDataBuilder
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class BuildMonthlyPdfReportDataUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val observeAnalyticsUseCase: ObserveAnalyticsUseCase,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val dateTimeProvider: () -> LocalDateTime = { LocalDateTime.now() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    suspend operator fun invoke(referenceDate: LocalDate = dateProvider()): MonthlyPdfReportData {
        val settings = budgetRepository.getSettingsSnapshot()
        val analytics = observeAnalyticsUseCase(referenceDate).first()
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
            zoneId = zoneIdProvider()
        )
    }
}
