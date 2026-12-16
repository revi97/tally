package com.rev.onenumber.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [SpendEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(SpendConverters::class)
abstract class SpendDatabase : RoomDatabase() {
    abstract fun spendDao(): SpendDao

    companion object {
        @Volatile
        private var instance: SpendDatabase? = null

        fun getInstance(context: Context): SpendDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpendDatabase::class.java,
                    "one_number.db"
                ).build().also { instance = it }
            }
        }
    }
}
