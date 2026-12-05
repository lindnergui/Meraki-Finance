package com.meraki.financas

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.service.MerakiNotificationHelper
import com.meraki.financas.ui.navigation.MerakiNavHost
import com.meraki.financas.ui.theme.MerakiTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingNavigationTrigger = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        handleNavigationIntent(intent)

        setContent {
            val navigateToPendingTrigger by pendingNavigationTrigger.collectAsStateWithLifecycle()
            MerakiTheme {
                MerakiNavHost(navigateToPendingTrigger = navigateToPendingTrigger)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(MerakiNotificationHelper.EXTRA_NAVIGATE_TO_PENDING, false) == true) {
            intent.removeExtra(MerakiNotificationHelper.EXTRA_NAVIGATE_TO_PENDING)
            pendingNavigationTrigger.value += 1
        }
    }
}
