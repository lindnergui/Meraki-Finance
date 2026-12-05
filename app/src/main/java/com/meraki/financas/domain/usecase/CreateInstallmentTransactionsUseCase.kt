package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.util.InstallmentAmountMode
import com.meraki.financas.domain.util.InstallmentCalculator
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class CreateInstallmentTransactionsUseCase(
    private val transactionRepository: TransactionRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() },
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() }
) {
    suspend fun createManualInstallments(
        baseAmountCents: Long,
        amountMode: InstallmentAmountMode,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        totalInstallments: Int,
        firstTimestampMillis: Long,
        notes: String? = null
    ): BudgetAlertEvent? {
        require(baseAmountCents > 0L) { "O valor da compra deve ser maior que zero." }
        require(merchantName.isNotBlank()) { "A descrição da compra não pode ser vazia." }

        val zoneId = zoneIdProvider()
        val normalizedMerchant = merchantName.trim()
        val normalizedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

        if (totalInstallments <= 1) {
            transactionRepository.addManualTransaction(
                amountCents = baseAmountCents,
                merchantName = normalizedMerchant,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                timestamp = firstTimestampMillis,
                notes = normalizedNotes
            )
        } else {
            val plan = InstallmentCalculator.generatePlan(
                baseAmountCents = baseAmountCents,
                totalInstallments = totalInstallments,
                mode = amountMode,
                firstTimestampMillis = firstTimestampMillis,
                zoneId = zoneId
            )
            val groupId = uuidProvider()
            val entities = plan.map { item ->
                TransactionEntity(
                    amountCents = item.amountCents,
                    merchantName = normalizedMerchant,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.MANUAL,
                    timestamp = item.timestamp,
                    notes = normalizedNotes,
                    installmentGroupId = groupId,
                    installmentNumber = item.installmentNumber,
                    installmentTotal = item.totalInstallments
                )
            }
            runInTransaction {
                transactionRepository.insertAll(entities)
            }
        }

        val firstInstallmentDate = Instant.ofEpochMilli(firstTimestampMillis)
            .atZone(zoneId)
            .toLocalDate()
        return evaluateBudgetAlertUseCase(
            categoryId = categoryId,
            referenceDate = firstInstallmentDate
        )
    }

    suspend fun confirmPendingAsInstallments(
        transaction: TransactionEntity,
        categoryId: Long,
        subcategoryId: Long?,
        totalInstallments: Int,
        baseAmountCents: Long = transaction.amountCents,
        amountMode: InstallmentAmountMode = InstallmentAmountMode.TOTAL_AMOUNT
    ): BudgetAlertEvent? {
        require(baseAmountCents > 0L) { "O valor da compra deve ser maior que zero." }
        val zoneId = zoneIdProvider()

        if (totalInstallments <= 1) {
            transactionRepository.confirmTransaction(
                transactionId = transaction.id,
                categoryId = categoryId,
                subcategoryId = subcategoryId
            )
        } else {
            val plan = InstallmentCalculator.generatePlan(
                baseAmountCents = baseAmountCents,
                totalInstallments = totalInstallments,
                mode = amountMode,
                firstTimestampMillis = transaction.timestamp,
                zoneId = zoneId
            )
            val groupId = uuidProvider()
            val firstItem = plan.first()
            val updatedFirst = transaction.copy(
                amountCents = firstItem.amountCents,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                status = TransactionStatus.CONFIRMED,
                installmentGroupId = groupId,
                installmentNumber = firstItem.installmentNumber,
                installmentTotal = firstItem.totalInstallments
            )
            val futureItems = plan.drop(1).map { item ->
                TransactionEntity(
                    amountCents = item.amountCents,
                    merchantName = transaction.merchantName,
                    sourcePackage = transaction.sourcePackage,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    status = TransactionStatus.CONFIRMED,
                    origin = transaction.origin,
                    timestamp = item.timestamp,
                    notes = transaction.notes,
                    installmentGroupId = groupId,
                    installmentNumber = item.installmentNumber,
                    installmentTotal = item.totalInstallments
                )
            }

            runInTransaction {
                transactionRepository.update(updatedFirst)
                if (futureItems.isNotEmpty()) {
                    transactionRepository.insertAll(futureItems)
                }
            }
        }

        val firstInstallmentDate = Instant.ofEpochMilli(transaction.timestamp)
            .atZone(zoneId)
            .toLocalDate()
        return evaluateBudgetAlertUseCase(
            categoryId = categoryId,
            referenceDate = firstInstallmentDate
        )
    }
}
