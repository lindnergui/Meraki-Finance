package com.meraki.financas.di

import androidx.room.Room
import androidx.room.withTransaction
import com.meraki.financas.data.backup.BackupManager
import com.meraki.financas.data.diagnostics.LocalCrashLogger
import com.meraki.financas.data.local.AppDatabase
import com.meraki.financas.data.local.DatabaseSeeder
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.preferences.budgetDataStore
import com.meraki.financas.data.report.MonthlyPdfReportGenerator
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.RecurringExpenseRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticsBuffer
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.usecase.BuildMonthlyPdfReportDataUseCase
import com.meraki.financas.domain.usecase.CategorizeTransactionUseCase
import com.meraki.financas.domain.usecase.CreateInstallmentTransactionsUseCase
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.GenerateDueRecurringExpensesUseCase
import com.meraki.financas.domain.usecase.MatchKeywordRuleUseCase
import com.meraki.financas.domain.usecase.ObserveAnalyticsUseCase
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.domain.usecase.SearchTransactionsUseCase
import com.meraki.financas.domain.usecase.SplitTransactionUseCase
import com.meraki.financas.domain.usecase.UpdateTransactionUseCase
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.analytics.AnalyticsViewModel
import com.meraki.financas.ui.dashboard.DashboardViewModel
import com.meraki.financas.ui.navigation.RootViewModel
import com.meraki.financas.ui.onboarding.OnboardingViewModel
import com.meraki.financas.ui.pending.PendingViewModel
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.settings.ManageCategoriesViewModel
import com.meraki.financas.ui.settings.SettingsViewModel
import com.meraki.financas.ui.transactions.TransactionsViewModel
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import com.meraki.financas.ui.widget.WidgetDataProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Módulo principal do Koin para injeção de dependências do Meraki Finance.
 */
val appModule = module {
    // Banco de Dados (Room + KSP + Migrações Explícitas)
    single {
        Room.databaseBuilder(
            androidContext(),
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .build()
    }

    // DAOs
    single { get<AppDatabase>().incomeSourceDao() }
    single { get<AppDatabase>().categoryDao() }
    single { get<AppDatabase>().transactionDao() }
    single { get<AppDatabase>().keywordRuleDao() }
    single { get<AppDatabase>().budgetAlertLogDao() }
    single { get<AppDatabase>().recurringExpenseDao() }

    // Seed Inicial
    single { DatabaseSeeder(get(), get(), get()) { AppLanguageManager.resolveActiveLocale(androidContext()) } }

    // Preferências (DataStore)
    single { androidContext().budgetDataStore }
    single { BudgetPreferences(get()) }

    // Repositórios
    single { BudgetRepository(get(), get(), get(), get(), get()) }
    single { TransactionRepository(get()) }
    single { KeywordRuleRepository(get(), get()) }
    single { RecurringExpenseRepository(get()) }

    // Parser, Notificações, Diagnóstico, Relatórios, Widgets, Data Real & Backup
    single { CurrentDateProvider() }
    single { NotificationParser() }
    single { NotificationDiagnosticsBuffer() }
    single { MerakiNotificationHelper(androidContext()) }
    single { MerakiWidgetUpdater(androidContext()) }
    single { MonthlyPdfReportGenerator() }
    single { BackupManager(get(), get(), get(), get(), get(), get(), get(), get(), localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }) }

    // UseCases
    factory {
        ObserveMonthlyBudgetUseCase(
            budgetRepository = get(),
            transactionRepository = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    factory {
        ObserveAnalyticsUseCase(
            observeMonthlyBudgetUseCase = get(),
            budgetRepository = get(),
            transactionRepository = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    factory {
        BuildMonthlyPdfReportDataUseCase(
            budgetRepository = get(),
            transactionRepository = get(),
            observeAnalyticsUseCase = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    factory { MatchKeywordRuleUseCase(get()) }
    factory { CategorizeTransactionUseCase(get(), get(), get()) }
    factory { EvaluateBudgetAlertUseCase(get(), get(), get(), currentDateProvider = get()) }
    factory {
        val database = get<AppDatabase>()
        CreateInstallmentTransactionsUseCase(
            transactionRepository = get(),
            evaluateBudgetAlertUseCase = get(),
            runInTransaction = { block -> database.withTransaction { block() } }
        )
    }
    factory {
        val database = get<AppDatabase>()
        GenerateDueRecurringExpensesUseCase(
            recurringExpenseRepository = get(),
            transactionRepository = get(),
            budgetRepository = get(),
            evaluateBudgetAlertUseCase = get(),
            notificationHelper = get(),
            runInTransaction = { block -> database.withTransaction { block() } },
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    factory {
        ProcessIncomingNotificationUseCase(
            notificationParser = get(),
            budgetPreferences = get(),
            transactionRepository = get(),
            matchKeywordRuleUseCase = get(),
            keywordRuleRepository = get(),
            evaluateBudgetAlertUseCase = get(),
            diagnosticsBuffer = get()
        )
    }
    factory { UpdateTransactionUseCase(get(), get()) }
    factory {
        val database = get<AppDatabase>()
        SplitTransactionUseCase(
            transactionRepository = get(),
            evaluateBudgetAlertUseCase = get(),
            runInTransaction = { block -> database.withTransaction { block() } }
        )
    }
    factory {
        SearchTransactionsUseCase(
            budgetRepository = get(),
            transactionRepository = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }

    // Widgets & Segurança em Memória
    single { WidgetDataProvider(get(), get(), get()) }
    single { AppLockManager() }
    single { LocalCrashLogger(androidContext()) }

    // ViewModels
    viewModel { RootViewModel(get(), get(), get(), get()) }
    viewModel {
        OnboardingViewModel(
            budgetRepository = get(),
            databaseSeeder = get(),
            widgetUpdater = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    viewModel {
        DashboardViewModel(
            observeMonthlyBudgetUseCase = get(),
            budgetRepository = get(),
            transactionRepository = get(),
            keywordRuleRepository = get(),
            notificationParser = get(),
            evaluateBudgetAlertUseCase = get(),
            createInstallmentTransactionsUseCase = get(),
            updateTransactionUseCase = get(),
            splitTransactionUseCase = get(),
            notificationHelper = get(),
            currentDateProvider = get(),
            widgetUpdater = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    viewModel {
        PendingViewModel(
            transactionRepository = get(),
            budgetRepository = get(),
            keywordRuleRepository = get(),
            notificationParser = get(),
            categorizeTransactionUseCase = get(),
            createInstallmentTransactionsUseCase = get(),
            evaluateBudgetAlertUseCase = get(),
            splitTransactionUseCase = get(),
            notificationHelper = get(),
            widgetUpdater = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    viewModel {
        AnalyticsViewModel(
            observeAnalyticsUseCase = get(),
            budgetRepository = get(),
            buildMonthlyPdfReportDataUseCase = get(),
            monthlyPdfReportGenerator = get(),
            currentDateProvider = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    viewModel {
        SettingsViewModel(
            budgetRepository = get(),
            keywordRuleRepository = get(),
            recurringExpenseRepository = get(),
            generateDueRecurringExpensesUseCase = get(),
            diagnosticsBuffer = get(),
            backupManager = get(),
            processIncomingNotificationUseCase = get(),
            notificationHelper = get(),
            buildMonthlyPdfReportDataUseCase = get(),
            monthlyPdfReportGenerator = get(),
            currentDateProvider = get(),
            widgetUpdater = get(),
            crashLogger = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
    viewModel { ManageCategoriesViewModel(get(), get()) }
    viewModel {
        TransactionsViewModel(
            searchTransactionsUseCase = get(),
            updateTransactionUseCase = get(),
            splitTransactionUseCase = get(),
            transactionRepository = get(),
            budgetRepository = get(),
            keywordRuleRepository = get(),
            notificationParser = get(),
            notificationHelper = get(),
            widgetUpdater = get(),
            localeProvider = { AppLanguageManager.resolveActiveLocale(androidContext()) }
        )
    }
}
