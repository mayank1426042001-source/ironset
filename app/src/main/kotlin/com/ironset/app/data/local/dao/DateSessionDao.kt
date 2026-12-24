package com.ironset.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ironset.app.data.local.entity.DateSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DateSessionDao {
  @Query("SELECT * FROM date_session_snapshots WHERE userId = :userId ORDER BY dateIso DESC")
  fun observeAllForUser(userId: Long): Flow<List<DateSessionEntity>>

  @Query("SELECT * FROM date_session_snapshots WHERE userId = :userId AND dateIso >= :startIso AND dateIso <= :endIso ORDER BY dateIso ASC")
  fun observeForDateRange(userId: Long, startIso: String, endIso: String): Flow<List<DateSessionEntity>>

  @Query("SELECT * FROM date_session_snapshots WHERE userId = :userId ORDER BY dateIso DESC")
  suspend fun getAllForUser(userId: Long): List<DateSessionEntity>

  @Query("SELECT * FROM date_session_snapshots WHERE userId = :userId AND dateIso = :dateIso LIMIT 1")
  suspend fun getForDate(userId: Long, dateIso: String): DateSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(session: DateSessionEntity): Long

  @Query("DELETE FROM date_session_snapshots WHERE userId = :userId AND dateIso = :dateIso")
  suspend fun deleteForDate(userId: Long, dateIso: String)

  @Query("DELETE FROM date_session_snapshots WHERE userId = :userId")
  suspend fun deleteAllForUser(userId: Long)
}
