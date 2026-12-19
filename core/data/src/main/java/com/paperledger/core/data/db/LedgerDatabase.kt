package com.paperledger.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        AutopayEntity::class,
        MerchantRuleEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class LedgerDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun autopayDao(): AutopayDao
    abstract fun merchantRuleDao(): MerchantRuleDao

    companion object {
        /** v2: autopay plans can also be recurring income (type = "expense" | "income"). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE autopays ADD COLUMN type TEXT NOT NULL DEFAULT 'expense'")
            }
        }

        /** v3: autopay plans can repeat every N months (default 1 = monthly). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE autopays ADD COLUMN intervalMonths INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** v4: one-time plans remember when they were completed (null while active). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE autopays ADD COLUMN completedAt INTEGER")
            }
        }

        fun build(context: Context): LedgerDatabase =
            Room.databaseBuilder(context, LedgerDatabase::class.java, "paperledger.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
