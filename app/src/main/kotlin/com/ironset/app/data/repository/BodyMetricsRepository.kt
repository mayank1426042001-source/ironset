package com.ironset.app.data.repository

import com.ironset.app.data.local.dao.BodyMetricsDao
import com.ironset.app.data.local.entity.BodyMeasurementEntity
import com.ironset.app.data.local.entity.ProgressPhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate

class BodyMetricsRepository(
  private val bodyMetricsDao: BodyMetricsDao,
) {
  fun observeMeasurements(userId: Long): Flow<List<BodyMeasurementEntity>> =
    bodyMetricsDao.observeMeasurements(userId)

  fun observePhotos(userId: Long): Flow<List<ProgressPhotoEntity>> =
    bodyMetricsDao.observePhotos(userId)

  suspend fun saveMeasurement(
    userId: Long,
    dateIso: String = LocalDate.now().toString(),
    weightKg: Double? = null,
    chestCm: Double? = null,
    waistCm: Double? = null,
    armsCm: Double? = null,
    thighsCm: Double? = null,
    shouldersCm: Double? = null,
    hipsCm: Double? = null,
    notes: String? = null,
  ) = withContext(Dispatchers.IO) {
    val existing = bodyMetricsDao.getMeasurementForDate(userId, dateIso)
    bodyMetricsDao.upsertMeasurement(
      BodyMeasurementEntity(
        id = existing?.id ?: 0L,
        userId = userId,
        dateIso = dateIso,
        weightKg = weightKg,
        chestCm = chestCm,
        waistCm = waistCm,
        armsCm = armsCm,
        thighsCm = thighsCm,
        shouldersCm = shouldersCm,
        hipsCm = hipsCm,
        notes = notes?.trim()?.ifBlank { null },
        updatedAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun deleteMeasurement(id: Long) = withContext(Dispatchers.IO) {
    bodyMetricsDao.deleteMeasurementById(id)
  }

  suspend fun addProgressPhoto(
    userId: Long,
    imagePath: String,
    poseTag: String,
    weightKg: Double?,
    dateIso: String = LocalDate.now().toString(),
    notes: String? = null,
  ) = withContext(Dispatchers.IO) {
    bodyMetricsDao.insertPhoto(
      ProgressPhotoEntity(
        userId = userId,
        dateIso = dateIso,
        poseTag = poseTag.ifBlank { "Front" },
        imagePath = imagePath,
        weightKg = weightKg,
        notes = notes?.trim()?.ifBlank { null },
        createdAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun deleteProgressPhoto(id: Long) = withContext(Dispatchers.IO) {
    bodyMetricsDao.deletePhotoById(id)
  }
}
