package com.meraki.financas.data.local

import androidx.room.TypeConverter
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus

class MerakiTypeConverters {

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType =
        runCatching { CategoryType.valueOf(value) }.getOrDefault(CategoryType.EXPENSE)

    @TypeConverter
    fun fromTransactionStatus(value: TransactionStatus): String = value.name

    @TypeConverter
    fun toTransactionStatus(value: String): TransactionStatus =
        runCatching { TransactionStatus.valueOf(value) }.getOrDefault(TransactionStatus.PENDING)

    @TypeConverter
    fun fromTransactionOrigin(value: TransactionOrigin): String = value.name

    @TypeConverter
    fun toTransactionOrigin(value: String): TransactionOrigin =
        runCatching { TransactionOrigin.valueOf(value) }.getOrDefault(TransactionOrigin.MANUAL)

    @TypeConverter
    fun fromBudgetAlertLevel(value: BudgetAlertLevel): String = value.name

    @TypeConverter
    fun toBudgetAlertLevel(value: String): BudgetAlertLevel =
        runCatching { BudgetAlertLevel.valueOf(value) }.getOrDefault(BudgetAlertLevel.NORMAL)
}
