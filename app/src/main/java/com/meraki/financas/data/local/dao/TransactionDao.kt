package com.meraki.financas.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query(
        """
        SELECT * FROM transactions
        WHERE status = :status
          AND timestamp >= :startMillis
          AND timestamp < :endMillis
        ORDER BY timestamp DESC, id DESC
        """
    )
    fun observeConfirmedInPeriod(
        startMillis: Long,
        endMillis: Long,
        status: TransactionStatus = TransactionStatus.CONFIRMED
    ): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE status = :status
          AND timestamp >= :startMillis
          AND timestamp < :endMillis
        ORDER BY timestamp DESC, id DESC
        """
    )
    suspend fun getConfirmedInPeriod(
        startMillis: Long,
        endMillis: Long,
        status: TransactionStatus = TransactionStatus.CONFIRMED
    ): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE status = :status ORDER BY timestamp DESC, id DESC")
    fun observeAllConfirmed(
        status: TransactionStatus = TransactionStatus.CONFIRMED
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllSnapshot(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countByCategoryId(categoryId: Long): Int

    @Query(
        """
        UPDATE transactions
        SET categoryId = :toCategoryId,
            subcategoryId = NULL
        WHERE categoryId = :fromCategoryId
        """
    )
    suspend fun reassignCategory(fromCategoryId: Long, toCategoryId: Long)

    @Query("SELECT * FROM transactions WHERE splitGroupId = :splitGroupId ORDER BY id ASC")
    suspend fun getBySplitGroupId(splitGroupId: String): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE installmentGroupId = :installmentGroupId
        ORDER BY installmentNumber ASC, timestamp ASC, id ASC
        """
    )
    suspend fun getByInstallmentGroupId(installmentGroupId: String): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE status = :status
          AND installmentGroupId IS NOT NULL
          AND timestamp >= :startMillis
          AND timestamp < :endMillis
        ORDER BY timestamp ASC, id ASC
        """
    )
    fun observeConfirmedInstallmentsInRange(
        startMillis: Long,
        endMillis: Long,
        status: TransactionStatus = TransactionStatus.CONFIRMED
    ): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE recurringExpenseId = :recurringExpenseId
          AND recurringCycleKey = :recurringCycleKey
        LIMIT 1
        """
    )
    suspend fun findByRecurringAndCycle(
        recurringExpenseId: Long,
        recurringCycleKey: String
    ): TransactionEntity?

    @Query(
        """
        SELECT COALESCE(SUM(amountCents), 0) FROM transactions
        WHERE categoryId = :categoryId
          AND status = :status
          AND timestamp >= :startMillis
          AND timestamp < :endMillis
        """
    )
    suspend fun getConfirmedSpentForCategoryInPeriod(
        categoryId: Long,
        startMillis: Long,
        endMillis: Long,
        status: TransactionStatus = TransactionStatus.CONFIRMED
    ): Long

    @Query("SELECT * FROM transactions WHERE status = :status ORDER BY timestamp DESC, id DESC")
    fun observePending(status: TransactionStatus = TransactionStatus.PENDING): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status = :status ORDER BY timestamp DESC, id DESC")
    suspend fun getPendingSnapshot(status: TransactionStatus = TransactionStatus.PENDING): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE status = :status")
    fun observePendingCount(status: TransactionStatus = TransactionStatus.PENDING): Flow<Int>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE dedupHash = :dedupHash
          AND timestamp >= :sinceMillis
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecentByDedupHash(dedupHash: String, sinceMillis: Long): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE origin = :origin
          AND timestamp >= :minTimestamp
          AND timestamp <= :maxTimestamp
          AND (
              dedupHash = :dedupHash
              OR (
                  amountCents = :amountCents
                  AND sourcePackage IS NOT NULL
                  AND sourcePackage != :sourcePackage
              )
          )
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecentNotificationDuplicate(
        dedupHash: String,
        amountCents: Long,
        sourcePackage: String,
        minTimestamp: Long,
        maxTimestamp: Long,
        origin: TransactionOrigin = TransactionOrigin.NOTIFICATION
    ): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query(
        """
        UPDATE transactions
        SET categoryId = :categoryId,
            subcategoryId = :subcategoryId,
            status = :status
        WHERE id = :transactionId
        """
    )
    suspend fun updateCategorization(
        transactionId: Long,
        categoryId: Long,
        subcategoryId: Long?,
        status: TransactionStatus = TransactionStatus.CONFIRMED
    )

    @Query("UPDATE transactions SET status = :status WHERE id = :transactionId")
    suspend fun updateStatus(transactionId: Long, status: TransactionStatus)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        DELETE FROM transactions
        WHERE installmentGroupId = :installmentGroupId
          AND installmentNumber >= :fromInstallmentNumber
        """
    )
    suspend fun deleteFutureInstallments(installmentGroupId: String, fromInstallmentNumber: Int)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
