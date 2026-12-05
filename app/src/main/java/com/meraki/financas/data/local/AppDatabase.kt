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
import com.meraki.financas.data.local.dao.RecurringExpenseDao
import com.meraki.financas.data.local.dao.TransactionDao
import com.meraki.financas.data.local.entity.BudgetAlertLogEntity
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity

@Database(
    entities = [
        IncomeSourceEntity::class,
        CategoryEntity::class,
        SubcategoryEntity::class,
        TransactionEntity::class,
        KeywordRuleEntity::class,
        BudgetAlertLogEntity::class,
        RecurringExpenseEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(MerakiTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun incomeSourceDao(): IncomeSourceDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun keywordRuleDao(): KeywordRuleDao
    abstract fun budgetAlertLogDao(): BudgetAlertLogDao
    abstract fun recurringExpenseDao(): RecurringExpenseDao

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

        val MIGRATION_2_3_STATEMENTS: List<String> = listOf(
            "ALTER TABLE transactions ADD COLUMN installmentGroupId TEXT DEFAULT NULL",
            "ALTER TABLE transactions ADD COLUMN installmentNumber INTEGER DEFAULT NULL",
            "ALTER TABLE transactions ADD COLUMN installmentTotal INTEGER DEFAULT NULL",
            "ALTER TABLE transactions ADD COLUMN recurringExpenseId INTEGER DEFAULT NULL",
            "ALTER TABLE transactions ADD COLUMN recurringCycleKey TEXT DEFAULT NULL",
            "CREATE INDEX IF NOT EXISTS index_transactions_installmentGroupId ON transactions(installmentGroupId)",
            "CREATE INDEX IF NOT EXISTS index_transactions_recurringExpenseId_recurringCycleKey ON transactions(recurringExpenseId, recurringCycleKey)",
            """
            CREATE TABLE IF NOT EXISTS `recurring_expenses` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `amountCents` INTEGER NOT NULL,
                `categoryId` INTEGER NOT NULL,
                `subcategoryId` INTEGER,
                `dayOfMonth` INTEGER NOT NULL,
                `notes` TEXT,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`subcategoryId`) REFERENCES `subcategories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS `index_recurring_expenses_categoryId` ON `recurring_expenses` (`categoryId`)",
            "CREATE INDEX IF NOT EXISTS `index_recurring_expenses_subcategoryId` ON `recurring_expenses` (`subcategoryId`)",
            "CREATE INDEX IF NOT EXISTS `index_recurring_expenses_isActive` ON `recurring_expenses` (`isActive`)"
        )

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_STATEMENTS.forEach { sql ->
                    db.execSQL(sql)
                }
            }
        }
    }
}
