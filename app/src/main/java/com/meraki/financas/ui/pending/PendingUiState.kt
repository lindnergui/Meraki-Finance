package com.meraki.financas.ui.pending

import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity

data class PendingTransactionItem(
    val transaction: TransactionEntity,
    val bankLabel: String,
    val suggestedKeyword: String,
    val detectedInstallments: Int? = null,
    val amountIsPerInstallment: Boolean = false
)

data class SimulationPreset(
    val id: String,
    val label: String,
    val bankLabel: String,
    val packageName: String,
    val title: String,
    val text: String
)

sealed interface PendingEvent {
    data class ShowSnackbar(
        val message: String,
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
    val hideValues: Boolean = false
) {
    val pendingCount: Int
        get() = items.size

    companion object {
        val SIMULATION_PRESETS: List<SimulationPreset> = listOf(
            SimulationPreset(
                id = "nubank_credit",
                label = "Nubank Crédito",
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 42,90 APROVADA em PADARIA SAO JOAO para o cartão com final 1234."
            ),
            SimulationPreset(
                id = "itau_cards",
                label = "Itaú Cartões (regra iFood)",
                bankLabel = "Itaú Cartões",
                packageName = "com.itaucard.activity",
                title = "Itaú Cartões",
                text = "Compra aprovada no cartão final 5678 em IFOOD *IFOOD no valor de R$ 65,50"
            ),
            SimulationPreset(
                id = "nubank_pix_out",
                label = "Nubank Pix Enviado",
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Pix enviado",
                text = "Você enviou um Pix de R$ 150,00 para ACADEMIA SMARTFIT"
            ),
            SimulationPreset(
                id = "inter_debit",
                label = "Banco Inter Débito",
                bankLabel = "Banco Inter",
                packageName = "br.com.intermedium",
                title = "Banco Inter",
                text = "Compra no débito aprovada de R$ 48,50 em DROGARIA ARAUJO"
            ),
            SimulationPreset(
                id = "c6_credit",
                label = "C6 Bank Crédito",
                bankLabel = "C6 Bank",
                packageName = "com.c6bank.app",
                title = "C6 Bank",
                text = "Compra aprovada no cartão final 4321: R$ 89,90 em CARREFOUR"
            ),
            SimulationPreset(
                id = "nubank_installment",
                label = "Compra Parcelada (6x)",
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 300,00 APROVADA em LOJAS AMERICANAS em 6x no cartão final 1234."
            ),
            SimulationPreset(
                id = "nubank_pix_in",
                label = "Nubank Pix Recebido (ruído)",
                bankLabel = "Nubank",
                packageName = "com.nu.production",
                title = "Pix recebido",
                text = "Você recebeu um Pix de R$ 300,00 de CARLOS"
            )
        )
    }
}
