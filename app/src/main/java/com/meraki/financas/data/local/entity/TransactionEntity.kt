package com.meraki.financas.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = SubcategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["subcategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["subcategoryId"]),
        Index(value = ["dedupHash"]),
        Index(value = ["status", "timestamp"]),
        Index(value = ["splitGroupId"]),
        Index(value = ["installmentGroupId"]),
        Index(value = ["recurringExpenseId", "recurringCycleKey"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountCents: Long,
    val merchantName: String,
    val rawNotificationText: String? = null,
    val sourcePackage: String? = null,
    val categoryId: Long? = null,
    val subcategoryId: Long? = null,
    val status: TransactionStatus,
    val origin: TransactionOrigin,
    val timestamp: Long,
    val dedupHash: String? = null,
    val notes: String? = null,
    val splitGroupId: String? = null,
    val installmentGroupId: String? = null,
    val installmentNumber: Int? = null,
    val installmentTotal: Int? = null,
    val recurringExpenseId: Long? = null,
    val recurringCycleKey: String? = null
)
