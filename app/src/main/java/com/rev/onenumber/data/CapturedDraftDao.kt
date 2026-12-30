package com.rev.onenumber.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CapturedDraftDao {
    @Query("SELECT * FROM captured_drafts ORDER BY timestampMillis DESC, id DESC")
    fun observePendingNewestFirst(): Flow<List<CapturedDraftEntity>>

    @Query("SELECT * FROM captured_drafts ORDER BY timestampMillis DESC, id DESC")
    suspend fun getPendingNewestFirst(): List<CapturedDraftEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfUnique(draft: CapturedDraftEntity): Long

    @Query("DELETE FROM captured_drafts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM captured_drafts")
    suspend fun deleteAll()

    @Query("DELETE FROM captured_drafts WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}
