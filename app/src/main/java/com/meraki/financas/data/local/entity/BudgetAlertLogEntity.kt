package com.meraki.financas.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.meraki.financas.domain.model.BudgetAlertLevel

@Entity(
    tableName = "budget_alert_logs",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cycleKey", "categoryId", "alertLevel"], unique = true),
        Index(value = ["categoryId"])
    ]
)
data class BudgetAlertLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cycleKey: String,
    val categoryId: Long,
    val alertLevel: BudgetAlertLevel,
    val notifiedAt: Long = System.currentTimeMillis()
)
