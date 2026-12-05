package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

data class SplitPartInput(
    val categoryId: Long,
    val subcategoryId: Long?,
    val amountCents: Long,
    val notes: String? = null
)

data class SplitTransactionResult(
    val splitGroupId: String,
    val partsCount: Int,
    val alertEvents: List<BudgetAlertEvent>
)

/**
 * Divide um lançamento existente ou cria um novo lançamento dividido entre múltiplas categorias
 * garantindo soma exata e `splitGroupId` compartilhado.
 */
class SplitTransactionUseCase(
    private val transactionRepository: TransactionRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    suspend operator fun invoke(
        existingTransactionId: Long?,
        totalAmountCents: Long,
        merchantName: String,
        timestamp: Long,
        parts: List<SplitPartInput>,
        notes: String? = null
    ): Result<SplitTransactionResult> = runCatching {
        require(parts.size >= 2) { "Divida o gasto em pelo menos 2 partes." }
        require(totalAmountCents > 0L) { "O valor total deve ser maior que zero." }
        require(parts.all { it.amountCents > 0L }) {
            "Todas as partes devem ter valor maior que zero."
        }
        require(parts.all { it.categoryId > 0L }) {
            "Selecione uma categoria válida para cada parte."
        }

        val partsSum = parts.sumOf { it.amountCents }
        require(partsSum == totalAmountCents) {
            "A soma das partes deve corresponder exatamente ao valor total."
        }

        val cleanSharedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val splitGroupId = uuidProvider()

        runInTransaction {
            if (existingTransactionId != null) {
                val original = transactionRepository.getById(existingTransactionId)
                    ?: throw IllegalArgumentException("Lançamento original não encontrado.")
                val cleanMerchant = merchantName.trim().ifEmpty { original.merchantName }
                val firstPart = parts.first()
                val firstNotes = firstPart.notes?.trim()?.takeIf { it.isNotEmpty() }
                    ?: cleanSharedNotes
                    ?: original.notes

                transactionRepository.update(
                    original.copy(
                        amountCents = firstPart.amountCents,
                        merchantName = cleanMerchant,
                        categoryId = firstPart.categoryId,
                        subcategoryId = firstPart.subcategoryId,
                        status = TransactionStatus.CONFIRMED,
                        timestamp = timestamp,
                        notes = firstNotes,
                        splitGroupId = splitGroupId
                    )
                )

                val siblingEntities = parts.drop(1).map { part ->
                    val partNotes = part.notes?.trim()?.takeIf { it.isNotEmpty() }
                        ?: cleanSharedNotes
                        ?: original.notes
                    TransactionEntity(
                        id = 0L,
                        amountCents = part.amountCents,
                        merchantName = cleanMerchant,
                        rawNotificationText = original.rawNotificationText,
                        sourcePackage = original.sourcePackage,
                        categoryId = part.categoryId,
                        subcategoryId = part.subcategoryId,
                        status = TransactionStatus.CONFIRMED,
                        origin = original.origin,
                        timestamp = timestamp,
                        dedupHash = null,
                        notes = partNotes,
                        splitGroupId = splitGroupId
                    )
                }
                transactionRepository.insertAll(siblingEntities)
            } else {
                val cleanMerchant = merchantName.trim()
                require(cleanMerchant.isNotEmpty()) { "Informe a descrição ou estabelecimento." }

                val entities = parts.map { part ->
                    val partNotes = part.notes?.trim()?.takeIf { it.isNotEmpty() } ?: cleanSharedNotes
                    TransactionEntity(
                        id = 0L,
                        amountCents = part.amountCents,
                        merchantName = cleanMerchant,
                        rawNotificationText = null,
                        sourcePackage = null,
                        categoryId = part.categoryId,
                        subcategoryId = part.subcategoryId,
                        status = TransactionStatus.CONFIRMED,
                        origin = TransactionOrigin.MANUAL,
                        timestamp = timestamp,
                        dedupHash = null,
                        notes = partNotes,
                        splitGroupId = splitGroupId
                    )
                }
                transactionRepository.insertAll(entities)
            }
        }

        val txDate = Instant.ofEpochMilli(timestamp)
            .atZone(zoneIdProvider())
            .toLocalDate()
        val alerts = parts
            .map { it.categoryId }
            .distinct()
            .mapNotNull { categoryId ->
                evaluateBudgetAlertUseCase(
                    categoryId = categoryId,
                    referenceDate = txDate
                )
            }

        SplitTransactionResult(
            splitGroupId = splitGroupId,
            partsCount = parts.size,
            alertEvents = alerts
        )
    }
}
