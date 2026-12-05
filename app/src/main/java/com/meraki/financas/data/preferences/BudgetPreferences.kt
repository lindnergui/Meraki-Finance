package com.meraki.financas.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.budgetDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meraki_budget_preferences"
)

data class BudgetSettings(
    val onboardingCompleted: Boolean = false,
    val billingCycleStartDay: Int = BudgetPreferences.DEFAULT_BILLING_CYCLE_START_DAY,
    val alertsEnabled: Boolean = true,
    val warningThresholdPercent: Int = BudgetPreferences.DEFAULT_WARNING_THRESHOLD_PERCENT,
    val monitoredPackages: Set<String> = BudgetPreferences.DEFAULT_MONITORED_PACKAGES
)

class BudgetPreferences(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BILLING_CYCLE_START_DAY = intPreferencesKey("billing_cycle_start_day")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        val WARNING_THRESHOLD_PERCENT = intPreferencesKey("warning_threshold_percent")
        val MONITORED_PACKAGES = stringSetPreferencesKey("monitored_packages")
    }

    private val safePreferences: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
    }

    val settingsFlow: Flow<BudgetSettings> = safePreferences.map { prefs ->
        BudgetSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            billingCycleStartDay = (prefs[Keys.BILLING_CYCLE_START_DAY]
                ?: DEFAULT_BILLING_CYCLE_START_DAY).coerceIn(1, 28),
            alertsEnabled = prefs[Keys.ALERTS_ENABLED] ?: true,
            warningThresholdPercent = (prefs[Keys.WARNING_THRESHOLD_PERCENT]
                ?: DEFAULT_WARNING_THRESHOLD_PERCENT).coerceIn(1, 99),
            monitoredPackages = prefs[Keys.MONITORED_PACKAGES] ?: DEFAULT_MONITORED_PACKAGES
        )
    }

    val onboardingCompleted: Flow<Boolean> = settingsFlow.map { it.onboardingCompleted }
    val billingCycleStartDay: Flow<Int> = settingsFlow.map { it.billingCycleStartDay }
    val alertsEnabled: Flow<Boolean> = settingsFlow.map { it.alertsEnabled }
    val warningThresholdPercent: Flow<Int> = settingsFlow.map { it.warningThresholdPercent }
    val monitoredPackages: Flow<Set<String>> = settingsFlow.map { it.monitoredPackages }

    suspend fun getSnapshot(): BudgetSettings = settingsFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setBillingCycleStartDay(day: Int) {
        require(day in 1..28) { "O dia inicial do ciclo deve estar entre 1 e 28." }
        dataStore.edit { prefs ->
            prefs[Keys.BILLING_CYCLE_START_DAY] = day
        }
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setWarningThresholdPercent(percent: Int) {
        require(percent in 1..99) { "O limite de atenção deve estar entre 1% e 99%." }
        dataStore.edit { prefs ->
            prefs[Keys.WARNING_THRESHOLD_PERCENT] = percent
        }
    }

    suspend fun setMonitoredPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.MONITORED_PACKAGES] = packages
        }
    }

    suspend fun toggleMonitoredPackage(packageName: String, enabled: Boolean) {
        val normalizedPkg = packageName.trim()
        if (normalizedPkg.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.MONITORED_PACKAGES] ?: DEFAULT_MONITORED_PACKAGES
            prefs[Keys.MONITORED_PACKAGES] = if (enabled) {
                current + normalizedPkg
            } else {
                current - normalizedPkg
            }
        }
    }

    companion object {
        const val DEFAULT_BILLING_CYCLE_START_DAY = 1
        const val DEFAULT_WARNING_THRESHOLD_PERCENT = 80
        const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"

        val DEFAULT_MONITORED_PACKAGES: Set<String> = setOf(
            "com.nu.production",
            "com.itau",
            "com.itaucard.activity",
            "com.itau.pers"
        )
    }
}
