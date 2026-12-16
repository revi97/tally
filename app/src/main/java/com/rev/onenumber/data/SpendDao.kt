package com.rev.onenumber.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SpendDao {
    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM spends WHERE timestampMillis >= :startMillis")
    fun observeSumSince(startMillis: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM spends WHERE timestampMillis >= :startMillis")
    suspend fun getSumSince(startMillis: Long): Long

    @Query("SELECT * FROM spends ORDER BY timestampMillis DESC, id DESC")
    fun observeAllNewestFirst(): Flow<List<SpendEntity>>

    @Query("SELECT * FROM spends ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllNewestFirst(): List<SpendEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(spend: SpendEntity): Long

    @Update
    suspend fun update(spend: SpendEntity)

    @Query("DELETE FROM spends WHERE id = :id")
    suspend fun deleteById(id: Long)
}
