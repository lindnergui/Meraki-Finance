package com.meraki.financas.di

import androidx.room.Room
import com.meraki.financas.data.backup.BackupManager
import com.meraki.financas.data.local.AppDatabase
import com.meraki.financas.data.local.DatabaseSeeder
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.preferences.budgetDataStore
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.usecase.CategorizeTransactionUseCase
import com.meraki.financas.domain.usecase.EvaluateBudgetAlertUseCase
import com.meraki.financas.domain.usecase.MatchKeywordRuleUseCase
import com.meraki.financas.domain.usecase.ObserveAnalyticsUseCase
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.analytics.AnalyticsViewModel
import com.meraki.financas.ui.dashboard.DashboardViewModel
import com.meraki.financas.ui.navigation.RootViewModel
import com.meraki.financas.ui.onboarding.OnboardingViewModel
import com.meraki.financas.ui.pending.PendingViewModel
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.settings.SettingsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Módulo principal do Koin para injeção de dependências do Meraki Finanças.
 */
val appModule = module {
    // Banco de Dados (Room + KSP)
    single {
        Room.databaseBuilder(
            androidContext(),
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        ).build()
    }

    // DAOs
    single { get<AppDatabase>().incomeSourceDao() }
    single { get<AppDatabase>().categoryDao() }
    single { get<AppDatabase>().transactionDao() }
    single { get<AppDatabase>().keywordRuleDao() }
    single { get<AppDatabase>().budgetAlertLogDao() }

    // Seed Inicial
    single { DatabaseSeeder(get(), get(), get()) }

    // Preferências (DataStore)
    single { androidContext().budgetDataStore }
    single { BudgetPreferences(get()) }

    // Repositórios
    single { BudgetRepository(get(), get(), get()) }
    single { TransactionRepository(get()) }
    single { KeywordRuleRepository(get(), get()) }

    // Parser, Notificações & Backup
    single { NotificationParser() }
    single { MerakiNotificationHelper(androidContext()) }
    single { BackupManager(get(), get(), get(), get(), get(), get(), get()) }

    // UseCases
    factory { ObserveMonthlyBudgetUseCase(get(), get()) }
    factory { ObserveAnalyticsUseCase(get(), get(), get()) }
    factory { MatchKeywordRuleUseCase(get()) }
    factory { CategorizeTransactionUseCase(get(), get(), get()) }
    factory { EvaluateBudgetAlertUseCase(get(), get(), get()) }
    factory { ProcessIncomingNotificationUseCase(get(), get(), get(), get(), get(), get()) }

    // Segurança em Memória
    single { AppLockManager() }

    // ViewModels
    viewModel { RootViewModel(get(), get()) }
    viewModel { OnboardingViewModel(get(), get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get(), get()) }
    viewModel { PendingViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { AnalyticsViewModel(get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get()) }
}
