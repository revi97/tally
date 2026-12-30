package com.rev.onenumber.data

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SpendEntity::class, AppSettingEntity::class, CapturedDraftEntity::class],
    version = 6,
    exportSchema = true
)
@TypeConverters(SpendConverters::class)
abstract class SpendDatabase : RoomDatabase() {
    abstract fun spendDao(): SpendDao
    abstract fun settingsDao(): SettingsDao
    abstract fun capturedDraftDao(): CapturedDraftDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spends ADD COLUMN entryType TEXT NOT NULL DEFAULT 'SPEND'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `app_settings` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spends ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spends ADD COLUMN localCurrencyCode TEXT NOT NULL DEFAULT 'INR'")
                db.execSQL("ALTER TABLE spends ADD COLUMN entryAmountPaise INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE spends ADD COLUMN entryCurrencyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE spends ADD COLUMN exchangeRateText TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_spends_timestampMillis` ON `spends` (`timestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_spends_entryType_localCurrencyCode` ON `spends` (`entryType`, `localCurrencyCode`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `captured_drafts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`amountPaise` INTEGER NOT NULL, " +
                        "`currencyCode` TEXT NOT NULL DEFAULT 'INR', " +
                        "`entryType` TEXT NOT NULL, " +
                        "`paymentType` TEXT NOT NULL, " +
                        "`merchantNote` TEXT NOT NULL, " +
                        "`sourceLabel` TEXT NOT NULL, " +
                        "`fingerprint` TEXT NOT NULL, " +
                        "`timestampMillis` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_captured_drafts_timestampMillis` ON `captured_drafts` (`timestampMillis`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_captured_drafts_fingerprint` ON `captured_drafts` (`fingerprint`)")
            }
        }

        @Volatile
        private var instance: SpendDatabase? = null

        fun getInstance(context: Context): SpendDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpendDatabase::class.java,
                    "one_number.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { instance = it }
            }
        }

        @VisibleForTesting
        internal fun resetInstanceForTests() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
