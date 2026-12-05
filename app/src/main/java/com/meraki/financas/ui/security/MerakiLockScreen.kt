package com.meraki.financas.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.ui.components.MerakiBackground
import com.meraki.financas.ui.components.MerakiMonogramLogo
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

/**
 * Tela de bloqueio exibida sobre todo o app quando o desbloqueio biométrico/PIN está ativo.
 */
@Composable
fun MerakiLockScreen(
    userName: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val firstName = remember(userName) {
        userName
            .trim()
            .split(Regex("\\s+"))
            .firstOrNull { it.isNotEmpty() }
    }

    fun triggerAuthentication() {
        val hostActivity = activity
        if (hostActivity == null) {
            feedbackMessage = context.getString(R.string.lock_error_launch)
            return
        }
        feedbackMessage = null
        BiometricAuthHelper.authenticate(
            activity = hostActivity,
            onSuccess = onUnlocked,
            onError = { error ->
                feedbackMessage = error
            },
            onCancelled = {
                feedbackMessage = context.getString(R.string.lock_error_cancelled)
            }
        )
    }

    LaunchedEffect(Unit) {
        triggerAuthentication()
    }

    MerakiBackground(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MerakiMonogramLogo(
                    modifier = Modifier.size(84.dp),
                    showBackdrop = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = if (firstName != null) {
                        stringResource(R.string.lock_greeting, firstName)
                    } else {
                        stringResource(R.string.app_name)
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MerakiTextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.lock_subtitle_protected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MerakiTextSecondary,
                    textAlign = TextAlign.Center
                )

                val message = feedbackMessage
                if (!message.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiAlertWarning,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                MerakiPillButton(
                    text = stringResource(R.string.lock_unlock_cta),
                    leadingIcon = Icons.Rounded.LockOpen,
                    onClick = ::triggerAuthentication,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
