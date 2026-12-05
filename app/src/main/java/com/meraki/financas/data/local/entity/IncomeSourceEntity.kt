package com.meraki.financas.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "income_sources")
data class IncomeSourceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val amountCents: Long,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
