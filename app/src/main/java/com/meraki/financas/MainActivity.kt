package com.meraki.financas

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.navigation.MerakiNavHost
import com.meraki.financas.ui.navigation.RootViewModel
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.security.BiometricAuthHelper
import com.meraki.financas.ui.security.MerakiLockScreen
import com.meraki.financas.ui.theme.MerakiTheme
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.time.LocalDate

class MainActivity : AppCompatActivity() {

    private val rootViewModel: RootViewModel by viewModel()
    private val appLockManager: AppLockManager by inject()
    private val currentDateProvider: CurrentDateProvider by inject()
    private val widgetUpdater: MerakiWidgetUpdater by inject()

    private var lastSyncedRecurringDate: LocalDate? = null
    private val pendingNavigationTrigger = MutableStateFlow(0)
    private val addTransactionTrigger = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        splashScreen.setKeepOnScreenCondition {
            rootViewModel.uiState.value.isLoading
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                rootViewModel.uiState.collect { state ->
                    applyScreenshotProtection(state.blockScreenshots)
                    if (!state.isLoading) {
                        appLockManager.initializeColdStart(
                            biometricLockEnabled = state.biometricLockEnabled,
                            deviceSupportsAuth = BiometricAuthHelper.canAuthenticate(this@MainActivity)
                        )
                    }
                }
            }
        }

        handleNavigationIntent(intent)

        setContent {
            val rootState by rootViewModel.uiState.collectAsStateWithLifecycle()
            val isLocked by appLockManager.isLocked.collectAsStateWithLifecycle()
            val navigateToPendingTrigger by pendingNavigationTrigger.collectAsStateWithLifecycle()
            val openAddTransactionTrigger by addTransactionTrigger.collectAsStateWithLifecycle()

            MerakiTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    MerakiNavHost(
                        rootViewModel = rootViewModel,
                        isLocked = isLocked,
                        navigateToPendingTrigger = navigateToPendingTrigger,
                        openAddTransactionTrigger = openAddTransactionTrigger,
                        onPendingNavigationConsumed = { pendingNavigationTrigger.value = 0 },
                        onAddTransactionTriggerConsumed = { addTransactionTrigger.value = 0 }
                    )

                    if (isLocked && !rootState.isLoading) {
                        MerakiLockScreen(
                            userName = rootState.userName,
                            onUnlocked = { appLockManager.unlock() }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val state = rootViewModel.uiState.value
        if (!state.isLoading) {
            appLockManager.onAppForegrounded(
                biometricLockEnabled = state.biometricLockEnabled,
                deviceSupportsAuth = BiometricAuthHelper.canAuthenticate(this),
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                lockTimeoutSeconds = state.lockTimeoutSeconds
            )
        }
    }

    override fun onResume() {
        super.onResume()
        val dateRolledOver = currentDateProvider.refreshIfNeeded()
        val today = currentDateProvider.today()
        if (dateRolledOver || lastSyncedRecurringDate != today) {
            lastSyncedRecurringDate = today
            rootViewModel.syncRecurringExpenses()
        }
        if (dateRolledOver) {
            widgetUpdater.requestUpdateAll()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            appLockManager.onAppBackgrounded(SystemClock.elapsedRealtime())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun applyScreenshotProtection(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent == null) return
        if (consumeBooleanExtra(intent, MerakiNotificationHelper.EXTRA_NAVIGATE_TO_PENDING)) {
            pendingNavigationTrigger.value += 1
        }
        if (consumeBooleanExtra(intent, EXTRA_OPEN_ADD_TRANSACTION)) {
            addTransactionTrigger.value += 1
        }
    }

    private fun consumeBooleanExtra(intent: Intent, key: String): Boolean {
        val extras = intent.extras ?: return false
        if (!extras.containsKey(key)) return false
        val matched = intent.getBooleanExtra(key, false) ||
            intent.getStringExtra(key).equals("true", ignoreCase = true)
        intent.removeExtra(key)
        return matched
    }

    companion object {
        const val EXTRA_OPEN_ADD_TRANSACTION = "open_add_transaction"
    }
}
