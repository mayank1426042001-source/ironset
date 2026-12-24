package com.ironset.app.data.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ImageStorageHelper(private val context: Context) {
  suspend fun persistImage(uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
      val dir = File(context.filesDir, "exercise_images").apply { mkdirs() }
      val dest = File(dir, "ex_${UUID.randomUUID()}.jpg")
      context.contentResolver.openInputStream(uri)?.use { input ->
        dest.outputStream().use { output ->
          input.copyTo(output)
        }
      } ?: return@withContext null
      dest.absolutePath
    } catch (_: Exception) {
      null
    }
  }
}
