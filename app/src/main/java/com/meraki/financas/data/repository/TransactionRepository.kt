package com.meraki.financas.data.repository

import com.meraki.financas.data.local.dao.TransactionDao
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val transactionDao: TransactionDao
) {
    fun observeAllConfirmed(): Flow<List<TransactionEntity>> =
        transactionDao.observeAllConfirmed()

    fun observeConfirmedInPeriod(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeConfirmedInPeriod(startMillis = startMillis, endMillis = endMillis)

    suspend fun getConfirmedInPeriod(startMillis: Long, endMillis: Long): List<TransactionEntity> =
        transactionDao.getConfirmedInPeriod(startMillis = startMillis, endMillis = endMillis)

    suspend fun getConfirmedSpentForCategoryInPeriod(
        categoryId: Long,
        startMillis: Long,
        endMillis: Long
    ): Long = transactionDao.getConfirmedSpentForCategoryInPeriod(
        categoryId = categoryId,
        startMillis = startMillis,
        endMillis = endMillis
    )

    fun observePending(): Flow<List<TransactionEntity>> =
        transactionDao.observePending()

    suspend fun getPendingSnapshot(): List<TransactionEntity> =
        transactionDao.getPendingSnapshot()

    fun observePendingCount(): Flow<Int> =
        transactionDao.observePendingCount()

    suspend fun getById(id: Long): TransactionEntity? =
        transactionDao.getById(id)

    suspend fun getBySplitGroupId(splitGroupId: String): List<TransactionEntity> =
        transactionDao.getBySplitGroupId(splitGroupId)

    suspend fun getByInstallmentGroupId(installmentGroupId: String): List<TransactionEntity> =
        transactionDao.getByInstallmentGroupId(installmentGroupId)

    fun observeConfirmedInstallmentsInRange(
        startMillis: Long,
        endMillis: Long
    ): Flow<List<TransactionEntity>> = transactionDao.observeConfirmedInstallmentsInRange(
        startMillis = startMillis,
        endMillis = endMillis
    )

    suspend fun findByRecurringAndCycle(
        recurringExpenseId: Long,
        recurringCycleKey: String
    ): TransactionEntity? = transactionDao.findByRecurringAndCycle(
        recurringExpenseId = recurringExpenseId,
        recurringCycleKey = recurringCycleKey
    )

    suspend fun countByCategoryId(categoryId: Long): Int =
        transactionDao.countByCategoryId(categoryId)

    suspend fun insertAll(transactions: List<TransactionEntity>) =
        transactionDao.insertAll(transactions)

    suspend fun isDuplicate(
        dedupHash: String,
        windowMillis: Long = DEFAULT_DEDUP_WINDOW_MILLIS,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (dedupHash.isBlank()) return false
        val sinceMillis = referenceTimeMillis - windowMillis
        return transactionDao.findRecentByDedupHash(dedupHash, sinceMillis) != null
    }

    suspend fun isNotificationDuplicate(
        dedupHash: String,
        amountCents: Long,
        sourcePackage: String,
        timestampMillis: Long,
        windowMillis: Long = DEFAULT_DEDUP_WINDOW_MILLIS
    ): Boolean {
        val minTimestamp = timestampMillis - windowMillis
        val maxTimestamp = timestampMillis + windowMillis
        return transactionDao.findRecentNotificationDuplicate(
            dedupHash = dedupHash,
            amountCents = amountCents,
            sourcePackage = sourcePackage,
            minTimestamp = minTimestamp,
            maxTimestamp = maxTimestamp
        ) != null
    }

    suspend fun insert(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun addManualTransaction(
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long = System.currentTimeMillis(),
        notes: String? = null
    ): Long {
        require(amountCents > 0L) { "O valor da transação deve ser maior que zero." }
        require(merchantName.isNotBlank()) { "A descrição da transação não pode ser vazia." }
        return transactionDao.insert(
            TransactionEntity(
                amountCents = amountCents,
                merchantName = merchantName.trim(),
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.MANUAL,
                timestamp = timestamp,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun confirmTransaction(
        transactionId: Long,
        categoryId: Long,
        subcategoryId: Long?
    ) {
        transactionDao.updateCategorization(
            transactionId = transactionId,
            categoryId = categoryId,
            subcategoryId = subcategoryId,
            status = TransactionStatus.CONFIRMED
        )
    }

    suspend fun dismissTransaction(transactionId: Long) {
        transactionDao.updateStatus(
            transactionId = transactionId,
            status = TransactionStatus.DISMISSED
        )
    }

    suspend fun restorePendingTransaction(transactionId: Long) {
        transactionDao.updateStatus(
            transactionId = transactionId,
            status = TransactionStatus.PENDING
        )
    }

    suspend fun update(transaction: TransactionEntity) {
        transactionDao.update(transaction)
    }

    suspend fun deleteById(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun deleteFutureInstallments(
        installmentGroupId: String,
        fromInstallmentNumber: Int
    ) {
        transactionDao.deleteFutureInstallments(
            installmentGroupId = installmentGroupId,
            fromInstallmentNumber = fromInstallmentNumber
        )
    }

    companion object {
        const val DEFAULT_DEDUP_WINDOW_MILLIS = 2L * 60L * 1000L
    }
}
