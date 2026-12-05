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
import com.meraki.financas.domain.util.CurrencyFormatter

class MerakiNotificationHelper(
    private val context: Context
) {
    private val notificationManagerCompat = NotificationManagerCompat.from(context)

    init {
        ensureChannelsCreated()
    }

    fun ensureChannelsCreated() {
        val systemManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val pendingChannel = NotificationChannel(
            CHANNEL_PENDING_ID,
            "Gastos pendentes",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notificações discretas quando um gasto capturado precisa de categorização."
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            "Alertas de orçamento",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos quando uma categoria de gastos atinge 80% ou 100% do limite."
        }

        systemManager.createNotificationChannel(pendingChannel)
        systemManager.createNotificationChannel(alertsChannel)
    }

    fun notifyPendingTransaction(
        transactionId: Long,
        merchantName: String,
        amountCents: Long
    ) {
        if (!hasNotificationPermission()) return

        ensureChannelsCreated()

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

        val formattedAmount = CurrencyFormatter.formatCents(amountCents)
        val contentText = "$formattedAmount em $merchantName — toque para categorizar"

        val notification = NotificationCompat.Builder(context, CHANNEL_PENDING_ID)
            .setSmallIcon(R.drawable.ic_notification_meraki)
            .setContentTitle("Novo gasto pendente")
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
        val percentText = CurrencyFormatter.formatPercentage(event.usagePercent, decimals = 0)
        val spentText = CurrencyFormatter.formatCents(event.spentCents)
        val limitText = CurrencyFormatter.formatCents(event.allocatedCents)

        return when (event.alertLevel) {
            BudgetAlertLevel.WARNING_80 ->
                "Atenção ao limite: ${event.categoryName}" to
                    "Você já usou $percentText ($spentText de $limitText) neste mês."

            BudgetAlertLevel.EXCEEDED_100 ->
                "Limite atingido: ${event.categoryName}" to
                    "Orçamento ultrapassado: $spentText de $limitText ($percentText)."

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
