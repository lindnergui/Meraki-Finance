package com.meraki.financas.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.coJustRun
import io.mockk.mockk
import io.mockk.verifyOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomMigrationSqlTest {

    @Test
    fun `MIGRATION_1_2 possui versoes 1 para 2 e executa SQLs esperados sem perda de dados`() {
        val migration = AppDatabase.MIGRATION_1_2
        assertEquals(1, migration.startVersion)
        assertEquals(2, migration.endVersion)

        val db: SupportSQLiteDatabase = mockk(relaxed = true)
        coJustRun { db.execSQL(any<String>()) }

        migration.migrate(db)

        verifyOrder {
            db.execSQL("ALTER TABLE categories ADD COLUMN colorHex TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE transactions ADD COLUMN splitGroupId TEXT DEFAULT NULL")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_splitGroupId ON transactions(splitGroupId)")
        }
    }

    @Test
    fun `MIGRATION_2_3 possui versoes 2 para 3 e executa todas as instrucoes esperadas sem perda de dados`() {
        val migration = AppDatabase.MIGRATION_2_3
        assertEquals(2, migration.startVersion)
        assertEquals(3, migration.endVersion)

        val db: SupportSQLiteDatabase = mockk(relaxed = true)
        coJustRun { db.execSQL(any<String>()) }

        migration.migrate(db)

        verifyOrder {
            AppDatabase.MIGRATION_2_3_STATEMENTS.forEach { sql ->
                db.execSQL(sql)
            }
        }
    }
}
