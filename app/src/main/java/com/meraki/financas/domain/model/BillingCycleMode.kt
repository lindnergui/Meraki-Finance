package com.meraki.financas.domain.model

/**
 * Define como a data de início de cada ciclo mensal de orçamento/salário é calculada.
 */
enum class BillingCycleMode(val labelPtBr: String) {
    FIXED_DAY("Dia fixo"),
    NTH_BUSINESS_DAY("Dia útil"),
    LAST_BUSINESS_DAY("Último dia útil");

    companion object {
        fun fromName(value: String?): BillingCycleMode {
            val normalized = value?.trim()?.uppercase() ?: return FIXED_DAY
            return entries.firstOrNull { it.name == normalized } ?: FIXED_DAY
        }
    }
}
