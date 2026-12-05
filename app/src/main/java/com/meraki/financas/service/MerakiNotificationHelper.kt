package com.meraki.financas.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.meraki.financas.MainActivity
import com.meraki.financas.R
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.util.AppLanguageManager

class MerakiNotificationHelper(
    private val context: Context
) {
    private val notificationManagerCompat = NotificationManagerCompat.from(context)

    init {
        ensureChannelsCreated()
    }

    fun ensureChannelsCreated() {
        val localized = AppLanguageManager.localizedContext(context)
        val systemManager = localized.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val pendingChannel = NotificationChannel(
            CHANNEL_PENDING_ID,
            localized.getString(R.string.notification_channel_pending_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = localized.getString(R.string.notification_channel_pending_desc)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            localized.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = localized.getString(R.string.notification_channel_alerts_desc)
        }

        systemManager.createNotificationChannel(pendingChannel)
        systemManager.createNotificationChannel(alertsChannel)
    }

    fun notifyPendingTransaction(
        transactionId: Long,
        merchantName: String,
        amountCents: Long,
        currency: SupportedCurrency = SupportedCurrency.BRL
    ) {
        if (!hasNotificationPermission()) return

        ensureChannelsCreated()
        val localized = AppLanguageManager.localizedContext(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAVIGATE_TO_PENDING, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            transactionId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedAmount = CurrencyFormatter.formatCents(amountCents, currency)
        val contentText = localized.getString(R.string.notification_pending_text, formattedAmount, merchantName)

        val notification = NotificationCompat.Builder(localized, CHANNEL_PENDING_ID)
            .setSmallIcon(R.drawable.ic_notification_meraki)
            .setContentTitle(localized.getString(R.string.notification_pending_title))
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = NOTIFICATION_ID_OFFSET + (transactionId % Int.MAX_VALUE).toInt()
        try {
            notificationManagerCompat.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Sem permissão POST_NOTIFICATIONS em runtime; ignorar silenciosamente.
        }
    }

    fun notifyBudgetAlert(event: BudgetAlertEvent) {
        if (!hasNotificationPermission()) return

        val (title, body) = buildBudgetAlertCopy(event) ?: return
        ensureChannelsCreated()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val requestCode = ALERT_REQUEST_CODE_OFFSET +
            (event.categoryId % 10_000L).toInt() * 10 +
            event.alertLevel.ordinal
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(R.drawable.ic_notification_meraki)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            notificationManagerCompat.notify(requestCode, notification)
        } catch (_: SecurityException) {
            // Sem permissão POST_NOTIFICATIONS em runtime; ignorar silenciosamente.
        }
    }

    private fun buildBudgetAlertCopy(event: BudgetAlertEvent): Pair<String, String>? {
        val localized = AppLanguageManager.localizedContext(context)
        val activeLocale = AppLanguageManager.resolveActiveLocale(localized)
        val percentText = CurrencyFormatter.formatPercentage(event.usagePercent, decimals = 0, locale = activeLocale)
        val spentText = CurrencyFormatter.formatCents(event.spentCents, event.currency)
        val limitText = CurrencyFormatter.formatCents(event.allocatedCents, event.currency)

        return when (event.alertLevel) {
            BudgetAlertLevel.WARNING_80 ->
                localized.getString(R.string.notification_budget_warning_title, event.categoryName) to
                    localized.getString(R.string.notification_budget_warning_text, percentText, spentText, limitText)

            BudgetAlertLevel.EXCEEDED_100 ->
                localized.getString(R.string.notification_budget_exceeded_title, event.categoryName) to
                    localized.getString(R.string.notification_budget_exceeded_text, spentText, limitText, percentText)

            else -> null
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return notificationManagerCompat.areNotificationsEnabled()
    }

    companion object {
        const val CHANNEL_PENDING_ID = "meraki_pending"
        const val CHANNEL_ALERTS_ID = "meraki_budget_alerts"
        const val EXTRA_NAVIGATE_TO_PENDING = "navigate_to_pending"
        private const val NOTIFICATION_ID_OFFSET = 10_000
        private const val ALERT_REQUEST_CODE_OFFSET = 50_000
    }
}
