package com.meraki.financas.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeSourceDao {

    @Query("SELECT * FROM income_sources WHERE isActive = 1 ORDER BY createdAt ASC, id ASC")
    fun observeActiveSources(): Flow<List<IncomeSourceEntity>>

    @Query("SELECT * FROM income_sources ORDER BY createdAt ASC, id ASC")
    fun observeAllSources(): Flow<List<IncomeSourceEntity>>

    @Query("SELECT * FROM income_sources ORDER BY createdAt ASC, id ASC")
    suspend fun getAllSourcesSnapshot(): List<IncomeSourceEntity>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM income_sources WHERE isActive = 1")
    fun observeTotalActiveIncomeCents(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM income_sources WHERE isActive = 1")
    suspend fun getTotalActiveIncomeCents(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: IncomeSourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sources: List<IncomeSourceEntity>)

    @Update
    suspend fun update(source: IncomeSourceEntity)

    @Delete
    suspend fun delete(source: IncomeSourceEntity)

    @Query("DELETE FROM income_sources WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM income_sources")
    suspend fun deleteAll()
}
