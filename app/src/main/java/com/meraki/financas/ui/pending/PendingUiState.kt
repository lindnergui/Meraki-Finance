package com.meraki.financas.ui.pending

import androidx.annotation.StringRes
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.ui.util.UiText

data class PendingTransactionItem(
    val transaction: TransactionEntity,
    val bankLabel: String,
    val suggestedKeyword: String,
    val detectedInstallments: Int? = null,
    val amountIsPerInstallment: Boolean = false
)

data class SimulationPreset(
    val id: String,
    @StringRes val labelRes: Int,
    val bankLabel: String,
    val packageName: String,
    val title: String,
    val text: String
)

sealed interface PendingEvent {
    data class ShowSnackbar(
        val message: UiText,
        val undoTransactionId: Long? = null,
        val isWarning: Boolean = false,
        val isCritical: Boolean = false
    ) : PendingEvent
}

data class PendingUiState(
    val isLoading: Boolean = true,
    val items: List<PendingTransactionItem> = emptyList(),
    val categoriesWithSubcategories: List<CategoryWithSubcategories> = emptyList(),
    val selectedForCategorization: PendingTransactionItem? = null,
    val selectedForSplit: PendingTransactionItem? = null,
    val isNotificationAccessGranted: Boolean = false,
    val hideValues: Boolean = false,
    val currency: SupportedCurrency = SupportedCurrency.BRL
) {
    val pendingCount: Int
        get() = items.size

    companion object {
        val SIMULATION_PRESETS: List<SimulationPreset> = listOf(
            SimulationPreset(
                id = "nubank_credit",
                labelRes = R.string.simulator_preset_nubank_credit,
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 42,90 APROVADA em PADARIA SAO JOAO para o cartão com final 1234."
            ),
            SimulationPreset(
                id = "itau_cards",
                labelRes = R.string.simulator_preset_itau_ifood,
                bankLabel = "Itaú Cartões",
                packageName = "com.itaucard.activity",
                title = "Itaú Cartões",
                text = "Compra aprovada no cartão final 5678 em IFOOD *IFOOD no valor de R$ 65,50"
            ),
            SimulationPreset(
                id = "nubank_pix_out",
                labelRes = R.string.simulator_preset_nubank_pix_out,
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Pix enviado",
                text = "Você enviou um Pix de R$ 150,00 para ACADEMIA SMARTFIT"
            ),
            SimulationPreset(
                id = "inter_debit",
                labelRes = R.string.simulator_preset_inter_debit,
                bankLabel = "Banco Inter",
                packageName = "br.com.intermedium",
                title = "Banco Inter",
                text = "Compra no débito aprovada de R$ 48,50 em DROGARIA ARAUJO"
            ),
            SimulationPreset(
                id = "c6_credit",
                labelRes = R.string.simulator_preset_c6_credit,
                bankLabel = "C6 Bank",
                packageName = "com.c6bank.app",
                title = "C6 Bank",
                text = "Compra aprovada no cartão final 4321: R$ 89,90 em CARREFOUR"
            ),
            SimulationPreset(
                id = "nubank_installment",
                labelRes = R.string.simulator_preset_nubank_installment,
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 300,00 APROVADA em LOJAS AMERICANAS em 6x no cartão final 1234."
            ),
            SimulationPreset(
                id = "nubank_pix_in",
                labelRes = R.string.simulator_preset_nubank_pix_in,
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Pix recebido",
                text = "Você recebeu um Pix de R$ 300,00 de CARLOS"
            ),
            SimulationPreset(
                id = "wise_usd",
                labelRes = R.string.simulator_preset_wise_usd,
                bankLabel = "Wise",
                packageName = "com.transferwise.android",
                title = "Wise",
                text = "You spent \$18.50 at STARBUCKS COFFEE using card ending in 4421"
            ),
            SimulationPreset(
                id = "revolut_eur",
                labelRes = R.string.simulator_preset_revolut_eur,
                bankLabel = "Revolut",
                packageName = "com.revolut.revolut",
                title = "Revolut",
                text = "You paid €42,90 at LIDL SUPERMARKET"
            )
        )
    }
}
