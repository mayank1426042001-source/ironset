package com.ironset.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ironset.app.data.local.entity.BodyMeasurementEntity
import com.ironset.app.data.local.entity.ProgressPhotoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyMetricsDao {
  @Query("SELECT * FROM body_measurements WHERE userId = :userId ORDER BY dateIso DESC")
  fun observeMeasurements(userId: Long): Flow<List<BodyMeasurementEntity>>

  @Query("SELECT * FROM body_measurements WHERE userId = :userId ORDER BY dateIso DESC")
  suspend fun getMeasurements(userId: Long): List<BodyMeasurementEntity>

  @Query("SELECT * FROM body_measurements WHERE userId = :userId AND dateIso = :dateIso LIMIT 1")
  suspend fun getMeasurementForDate(userId: Long, dateIso: String): BodyMeasurementEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMeasurement(measurement: BodyMeasurementEntity): Long

  @Query("DELETE FROM body_measurements WHERE id = :id")
  suspend fun deleteMeasurementById(id: Long)

  @Query("DELETE FROM body_measurements WHERE userId = :userId")
  suspend fun deleteMeasurementsForUser(userId: Long)

  @Query("SELECT * FROM progress_photos WHERE userId = :userId ORDER BY dateIso DESC, createdAt DESC")
  fun observePhotos(userId: Long): Flow<List<ProgressPhotoEntity>>

  @Query("SELECT * FROM progress_photos WHERE userId = :userId ORDER BY dateIso DESC, createdAt DESC")
  suspend fun getPhotos(userId: Long): List<ProgressPhotoEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPhoto(photo: ProgressPhotoEntity): Long

  @Query("DELETE FROM progress_photos WHERE id = :id")
  suspend fun deletePhotoById(id: Long)

  @Query("DELETE FROM progress_photos WHERE userId = :userId")
  suspend fun deletePhotosForUser(userId: Long)
}
