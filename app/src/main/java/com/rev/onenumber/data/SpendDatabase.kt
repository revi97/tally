package com.rev.onenumber.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SpendEntity::class],
    version = 2,
    exportSchema = true
)
@TypeConverters(SpendConverters::class)
abstract class SpendDatabase : RoomDatabase() {
    abstract fun spendDao(): SpendDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spends ADD COLUMN entryType TEXT NOT NULL DEFAULT 'SPEND'")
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
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
