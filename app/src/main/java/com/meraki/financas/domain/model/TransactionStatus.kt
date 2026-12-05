package com.meraki.financas.domain.model

/**
 * Status do ciclo de vida de uma transação no aplicativo.
 */
enum class TransactionStatus {
    CONFIRMED,
    PENDING,
    DISMISSED
}
