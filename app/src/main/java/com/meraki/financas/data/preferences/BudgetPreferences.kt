package com.meraki.financas.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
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
    val monitoredPackages: Set<String> = BudgetPreferences.DEFAULT_MONITORED_PACKAGES,
    val userName: String = "",
    val userAvatarBadge: String = BudgetPreferences.AVATAR_BADGE_INITIALS,
    val hideValues: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 0,
    val blockScreenshots: Boolean = false,
    val customMonitoredPackages: Set<String> = emptySet(),
    val diagnosticsCaptureEnabled: Boolean = false,
    val currencyCode: String = BudgetPreferences.DEFAULT_CURRENCY_CODE,
    val billingCycleMode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
    val billingCycleBusinessDay: Int = BudgetPreferences.DEFAULT_BILLING_CYCLE_BUSINESS_DAY
) {
    val currency: SupportedCurrency
        get() = SupportedCurrency.fromCode(currencyCode)

    val effectiveMonitoredPackages: Set<String>
        get() = monitoredPackages + customMonitoredPackages
}

class BudgetPreferences(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BILLING_CYCLE_START_DAY = intPreferencesKey("billing_cycle_start_day")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        val WARNING_THRESHOLD_PERCENT = intPreferencesKey("warning_threshold_percent")
        val MONITORED_PACKAGES = stringSetPreferencesKey("monitored_packages")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_AVATAR_BADGE = stringPreferencesKey("user_avatar_badge")
        val HIDE_VALUES = booleanPreferencesKey("hide_values")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val LOCK_TIMEOUT_SECONDS = intPreferencesKey("lock_timeout_seconds")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val CUSTOM_MONITORED_PACKAGES = stringSetPreferencesKey("custom_monitored_packages")
        val DIAGNOSTICS_CAPTURE_ENABLED = booleanPreferencesKey("diagnostics_capture_enabled")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val BILLING_CYCLE_MODE = stringPreferencesKey("billing_cycle_mode")
        val BILLING_CYCLE_BUSINESS_DAY = intPreferencesKey("billing_cycle_business_day")
    }

    private val safePreferences: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
    }

    val settingsFlow: Flow<BudgetSettings> = safePreferences.map { prefs ->
        val rawBadge = prefs[Keys.USER_AVATAR_BADGE]
        val safeBadge = if (rawBadge != null && rawBadge in VALID_AVATAR_BADGES) {
            rawBadge
        } else {
            AVATAR_BADGE_INITIALS
        }
        val rawTimeout = prefs[Keys.LOCK_TIMEOUT_SECONDS] ?: 0
        val safeTimeout = if (rawTimeout in LOCK_TIMEOUT_OPTIONS) rawTimeout else 0

        BudgetSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            billingCycleStartDay = (prefs[Keys.BILLING_CYCLE_START_DAY]
                ?: DEFAULT_BILLING_CYCLE_START_DAY).coerceIn(1, 28),
            alertsEnabled = prefs[Keys.ALERTS_ENABLED] ?: true,
            warningThresholdPercent = (prefs[Keys.WARNING_THRESHOLD_PERCENT]
                ?: DEFAULT_WARNING_THRESHOLD_PERCENT).coerceIn(1, 99),
            monitoredPackages = prefs[Keys.MONITORED_PACKAGES] ?: DEFAULT_MONITORED_PACKAGES,
            userName = prefs[Keys.USER_NAME].orEmpty().take(MAX_USER_NAME_LENGTH),
            userAvatarBadge = safeBadge,
            hideValues = prefs[Keys.HIDE_VALUES] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            lockTimeoutSeconds = safeTimeout,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: false,
            customMonitoredPackages = prefs[Keys.CUSTOM_MONITORED_PACKAGES] ?: emptySet(),
            diagnosticsCaptureEnabled = prefs[Keys.DIAGNOSTICS_CAPTURE_ENABLED] ?: false,
            currencyCode = SupportedCurrency.fromCode(prefs[Keys.CURRENCY_CODE]).code,
            billingCycleMode = BillingCycleMode.fromName(prefs[Keys.BILLING_CYCLE_MODE]),
            billingCycleBusinessDay = (prefs[Keys.BILLING_CYCLE_BUSINESS_DAY]
                ?: DEFAULT_BILLING_CYCLE_BUSINESS_DAY).coerceIn(
                BillingCycleCalculator.MIN_BUSINESS_DAY,
                BillingCycleCalculator.MAX_BUSINESS_DAY
            )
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

    suspend fun toggleBankPackages(packages: Set<String>, enabled: Boolean) {
        val normalized = packages.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.MONITORED_PACKAGES] ?: DEFAULT_MONITORED_PACKAGES
            prefs[Keys.MONITORED_PACKAGES] = if (enabled) {
                current + normalized
            } else {
                current - normalized
            }
        }
    }

    suspend fun setCustomMonitoredPackages(packages: Set<String>) {
        val sanitized = packages.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_MONITORED_PACKAGES] = sanitized
        }
    }

    suspend fun addCustomMonitoredPackage(packageName: String) {
        val normalizedPkg = packageName.trim()
        if (normalizedPkg.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_MONITORED_PACKAGES] ?: emptySet()
            prefs[Keys.CUSTOM_MONITORED_PACKAGES] = current + normalizedPkg
        }
    }

    suspend fun removeCustomMonitoredPackage(packageName: String) {
        val normalizedPkg = packageName.trim()
        if (normalizedPkg.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_MONITORED_PACKAGES] ?: emptySet()
            prefs[Keys.CUSTOM_MONITORED_PACKAGES] = current - normalizedPkg
        }
    }

    suspend fun setDiagnosticsCaptureEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DIAGNOSTICS_CAPTURE_ENABLED] = enabled
        }
    }

    suspend fun setUserName(name: String) {
        val sanitized = name.trim().take(MAX_USER_NAME_LENGTH)
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = sanitized
        }
    }

    suspend fun setUserAvatarBadge(badge: String) {
        val safeBadge = if (badge in VALID_AVATAR_BADGES) badge else AVATAR_BADGE_INITIALS
        dataStore.edit { prefs ->
            prefs[Keys.USER_AVATAR_BADGE] = safeBadge
        }
    }

    suspend fun setHideValues(hidden: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HIDE_VALUES] = hidden
        }
    }

    suspend fun toggleHideValues() {
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDE_VALUES] ?: false
            prefs[Keys.HIDE_VALUES] = !current
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) {
        val safeTimeout = if (seconds in LOCK_TIMEOUT_OPTIONS) seconds else 0
        dataStore.edit { prefs ->
            prefs[Keys.LOCK_TIMEOUT_SECONDS] = safeTimeout
        }
    }

    suspend fun setBlockScreenshots(block: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BLOCK_SCREENSHOTS] = block
        }
    }

    suspend fun setCurrencyCode(code: String) {
        val safeCurrency = SupportedCurrency.fromCode(code)
        dataStore.edit { prefs ->
            prefs[Keys.CURRENCY_CODE] = safeCurrency.code
        }
    }

    suspend fun setCurrency(currency: SupportedCurrency) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENCY_CODE] = currency.code
        }
    }

    suspend fun setBillingCycleMode(mode: BillingCycleMode) {
        dataStore.edit { prefs ->
            prefs[Keys.BILLING_CYCLE_MODE] = mode.name
        }
    }

    suspend fun setBillingCycleBusinessDay(businessDay: Int) {
        require(
            businessDay in BillingCycleCalculator.MIN_BUSINESS_DAY..BillingCycleCalculator.MAX_BUSINESS_DAY
        ) {
            "O dia útil do ciclo deve estar entre ${BillingCycleCalculator.MIN_BUSINESS_DAY} e ${BillingCycleCalculator.MAX_BUSINESS_DAY}."
        }
        dataStore.edit { prefs ->
            prefs[Keys.BILLING_CYCLE_BUSINESS_DAY] = businessDay
        }
    }

    suspend fun setBillingCycleConfig(
        mode: BillingCycleMode,
        startDay: Int,
        businessDay: Int
    ) {
        val safeStartDay = startDay.coerceIn(
            BillingCycleCalculator.MIN_FIXED_DAY,
            BillingCycleCalculator.MAX_FIXED_DAY
        )
        val safeBusinessDay = businessDay.coerceIn(
            BillingCycleCalculator.MIN_BUSINESS_DAY,
            BillingCycleCalculator.MAX_BUSINESS_DAY
        )
        dataStore.edit { prefs ->
            prefs[Keys.BILLING_CYCLE_MODE] = mode.name
            prefs[Keys.BILLING_CYCLE_START_DAY] = safeStartDay
            prefs[Keys.BILLING_CYCLE_BUSINESS_DAY] = safeBusinessDay
        }
    }

    companion object {
        const val DEFAULT_CURRENCY_CODE = "BRL"
        const val DEFAULT_BILLING_CYCLE_START_DAY = BillingCycleCalculator.DEFAULT_FIXED_DAY
        const val DEFAULT_BILLING_CYCLE_BUSINESS_DAY = BillingCycleCalculator.DEFAULT_BUSINESS_DAY
        const val MIN_BUSINESS_DAY = BillingCycleCalculator.MIN_BUSINESS_DAY
        const val MAX_BUSINESS_DAY = BillingCycleCalculator.MAX_BUSINESS_DAY
        const val DEFAULT_WARNING_THRESHOLD_PERCENT = 80
        const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
        const val MAX_USER_NAME_LENGTH = 30

        const val AVATAR_BADGE_INITIALS = "initials"
        const val AVATAR_BADGE_MONOGRAM = "monogram"
        const val AVATAR_BADGE_LEAF = "leaf"
        const val AVATAR_BADGE_BOLT = "bolt"
        const val AVATAR_BADGE_STAR = "star"

        val VALID_AVATAR_BADGES: List<String> = listOf(
            AVATAR_BADGE_INITIALS,
            AVATAR_BADGE_MONOGRAM,
            AVATAR_BADGE_LEAF,
            AVATAR_BADGE_BOLT,
            AVATAR_BADGE_STAR
        )

        val LOCK_TIMEOUT_OPTIONS: List<Int> = listOf(0, 60, 300)

        val DEFAULT_MONITORED_PACKAGES: Set<String> = setOf(
            "com.nu.production",
            "com.itau",
            "com.itaucard.activity",
            "com.itau.pers"
        )
    }
}
