package com.ironset.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ironset.app.data.local.entity.ProgramSnapshotEntity
import com.ironset.app.data.local.entity.ProgramTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgramTemplateDao {
  @Query("SELECT * FROM program_templates WHERE userId = :userId ORDER BY createdAt DESC")
  fun observeTemplates(userId: Long): Flow<List<ProgramTemplateEntity>>

  @Query("SELECT * FROM program_templates WHERE userId = :userId ORDER BY createdAt DESC")
  suspend fun getTemplatesOnce(userId: Long): List<ProgramTemplateEntity>

  @Query("SELECT * FROM program_templates WHERE id = :templateId LIMIT 1")
  suspend fun getById(templateId: Long): ProgramTemplateEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(template: ProgramTemplateEntity): Long

  @Query("DELETE FROM program_templates WHERE id = :templateId")
  suspend fun deleteById(templateId: Long)

  @Query("DELETE FROM program_templates WHERE userId = :userId")
  suspend fun deleteTemplatesForUser(userId: Long)

  // Automatic per-program live snapshots (prevents data loss when switching splits)
  @Query("SELECT * FROM program_snapshots WHERE userId = :userId AND programKey = :programKey LIMIT 1")
  suspend fun getSnapshot(userId: Long, programKey: String): ProgramSnapshotEntity?

  @Query("SELECT * FROM program_snapshots WHERE userId = :userId ORDER BY updatedAt DESC")
  suspend fun getAllSnapshots(userId: Long): List<ProgramSnapshotEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSnapshot(snapshot: ProgramSnapshotEntity): Long

  @Query("DELETE FROM program_snapshots WHERE userId = :userId AND programKey = :programKey")
  suspend fun deleteSnapshot(userId: Long, programKey: String)

  @Query("DELETE FROM program_snapshots WHERE userId = :userId")
  suspend fun deleteSnapshotsForUser(userId: Long)
}
