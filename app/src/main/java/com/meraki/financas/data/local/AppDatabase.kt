package com.meraki.financas.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.meraki.financas.data.local.dao.BudgetAlertLogDao
import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.IncomeSourceDao
import com.meraki.financas.data.local.dao.KeywordRuleDao
import com.meraki.financas.data.local.dao.TransactionDao
import com.meraki.financas.data.local.entity.BudgetAlertLogEntity
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity

@Database(
    entities = [
        IncomeSourceEntity::class,
        CategoryEntity::class,
        SubcategoryEntity::class,
        TransactionEntity::class,
        KeywordRuleEntity::class,
        BudgetAlertLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(MerakiTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun incomeSourceDao(): IncomeSourceDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun keywordRuleDao(): KeywordRuleDao
    abstract fun budgetAlertLogDao(): BudgetAlertLogDao

    companion object {
        const val DATABASE_NAME = "meraki_financas.db"

        val MIGRATION_1_2_STATEMENTS: List<String> = listOf(
            "ALTER TABLE categories ADD COLUMN colorHex TEXT DEFAULT NULL",
            "ALTER TABLE transactions ADD COLUMN splitGroupId TEXT DEFAULT NULL",
            "CREATE INDEX IF NOT EXISTS index_transactions_splitGroupId ON transactions(splitGroupId)"
        )

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_STATEMENTS.forEach { sql ->
                    db.execSQL(sql)
                }
            }
        }
    }
}
