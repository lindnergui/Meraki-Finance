package com.meraki.financas.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.meraki.financas.domain.model.CategoryType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val percentage: Int,
    val type: CategoryType,
    val iconKey: String,
    val displayOrder: Int,
    val colorHex: String? = null
)
