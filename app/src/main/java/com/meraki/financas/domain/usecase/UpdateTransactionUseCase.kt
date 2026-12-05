package com.meraki.financas.domain.usecase

import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.TransactionStatus
import java.time.Instant
import java.time.ZoneId

/**
 * Atualiza um lançamento existente e reavalia alertas de orçamento na categoria selecionada.
 */
class UpdateTransactionUseCase(
    private val transactionRepository: TransactionRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    suspend operator fun invoke(
        transactionId: Long,
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?
    ): Result<BudgetAlertEvent?> = runCatching {
        require(amountCents > 0L) { "O valor do lançamento deve ser maior que zero." }
        val cleanMerchant = merchantName.trim()
        require(cleanMerchant.isNotEmpty()) { "Informe a descrição ou estabelecimento." }
        require(categoryId > 0L) { "Selecione uma categoria válida." }

        val existing = transactionRepository.getById(transactionId)
            ?: throw IllegalArgumentException("Lançamento não encontrado.")

        val updated = existing.copy(
            amountCents = amountCents,
            merchantName = cleanMerchant,
            categoryId = categoryId,
            subcategoryId = subcategoryId,
            status = TransactionStatus.CONFIRMED,
            timestamp = timestamp,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }
        )
        transactionRepository.update(updated)

        val txDate = Instant.ofEpochMilli(timestamp)
            .atZone(zoneIdProvider())
            .toLocalDate()
        evaluateBudgetAlertUseCase(
            categoryId = categoryId,
            referenceDate = txDate
        )
    }
}
