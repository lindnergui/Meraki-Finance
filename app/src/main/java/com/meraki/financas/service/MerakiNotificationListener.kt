package com.meraki.financas.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.meraki.financas.domain.parser.RawNotificationInput
import com.meraki.financas.domain.usecase.NotificationProcessResult
import com.meraki.financas.domain.usecase.ProcessIncomingNotificationUseCase
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MerakiNotificationListener : NotificationListenerService(), KoinComponent {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processIncomingNotificationUseCase: ProcessIncomingNotificationUseCase by inject()
    private val notificationHelper: MerakiNotificationHelper by inject()
    private val widgetUpdater: MerakiWidgetUpdater by inject()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val input = runCatching {
            val statusBarNotification = sbn ?: return@runCatching null
            val sourcePackage = statusBarNotification.packageName ?: return@runCatching null
            if (sourcePackage == packageName) return@runCatching null

            val notification = statusBarNotification.notification ?: return@runCatching null
            val flags = notification.flags
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return@runCatching null
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return@runCatching null

            val extras = notification.extras ?: return@runCatching null
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            val timestamp = statusBarNotification.postTime.takeIf { it > 0L }
                ?: System.currentTimeMillis()

            RawNotificationInput(
                packageName = sourcePackage,
                title = title,
                text = text,
                bigText = bigText,
                timestamp = timestamp
            )
        }.getOrNull() ?: return

        serviceScope.launch {
            val result = runCatching { processIncomingNotificationUseCase(input) }.getOrNull()
            when (result) {
                is NotificationProcessResult.QueuedAsPending -> {
                    runCatching {
                        notificationHelper.notifyPendingTransaction(
                            transactionId = result.transactionId,
                            merchantName = result.merchantName,
                            amountCents = result.amountCents,
                            currency = result.currency
                        )
                    }
                    runCatching { widgetUpdater.requestUpdateAll() }
                }

                is NotificationProcessResult.AutoCategorized -> {
                    result.alertEvent?.let { alert ->
                        runCatching { notificationHelper.notifyBudgetAlert(alert) }
                    }
                    runCatching { widgetUpdater.requestUpdateAll() }
                }

                else -> Unit
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
