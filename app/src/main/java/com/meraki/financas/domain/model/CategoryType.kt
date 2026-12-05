package com.meraki.financas.domain.model

/**
 * Define o comportamento de monitoramento de orçamento de uma categoria.
 */
enum class CategoryType {
    /** Teto de gasto: alerta amarelo aos 80% e vermelho ao atingir/ultrapassar 100%. */
    EXPENSE,

    /** Meta de aporte: progresso positivo sem alerta negativo ao atingir 100%. */
    GOAL
}
