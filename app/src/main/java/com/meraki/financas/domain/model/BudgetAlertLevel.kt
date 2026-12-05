package com.meraki.financas.domain.model

/**
 * Nível semântico de alerta/progresso de uma categoria no ciclo mensal.
 */
enum class BudgetAlertLevel {
    NORMAL,
    WARNING_80,
    EXCEEDED_100,
    GOAL_REACHED
}
