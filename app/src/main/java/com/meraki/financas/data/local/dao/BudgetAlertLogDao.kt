package com.meraki.financas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.meraki.financas.data.local.entity.BudgetAlertLogEntity
import com.meraki.financas.domain.model.BudgetAlertLevel

@Dao
interface BudgetAlertLogDao {

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM budget_alert_logs
            WHERE cycleKey = :cycleKey
              AND categoryId = :categoryId
              AND alertLevel = :alertLevel
        )
        """
    )
    suspend fun exists(cycleKey: String, categoryId: Long, alertLevel: BudgetAlertLevel): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(log: BudgetAlertLogEntity): Long

    @Query("DELETE FROM budget_alert_logs WHERE cycleKey = :cycleKey")
    suspend fun deleteByCycle(cycleKey: String)

    @Query("DELETE FROM budget_alert_logs")
    suspend fun deleteAll()
}
