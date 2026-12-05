package com.meraki.financas.ui.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Dispara atualização assíncrona de todos os AppWidgets Glance sem bloquear UI ou notificações,
 * ignorando falhas de forma segura quando não há instâncias ativas na tela inicial.
 */
class MerakiWidgetUpdater(
    private val appContext: Context? = null
) {
    fun requestUpdateAll() {
        val ctx = appContext ?: return
        Companion.requestUpdateAll(ctx)
    }

    companion object {
        private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestUpdateAll(context: Context) {
            val appCtx = context.applicationContext ?: context
            updateScope.launch {
                runCatching { MerakiCompactWidget().updateAll(appCtx) }
                runCatching { MerakiBudgetWidget().updateAll(appCtx) }
            }
        }
    }
}
