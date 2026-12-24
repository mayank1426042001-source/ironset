package com.ironset.app.data.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

@Serializable
data class SupabaseAuthResult(
  @SerialName("access_token") val accessToken: String = "",
  @SerialName("refresh_token") val refreshToken: String = "",
  val user: SupabaseUserDto? = null,
)

@Serializable
data class SupabaseUserDto(
  val id: String = "",
  val email: String? = null,
)

data class RemoteCloudSnapshot(
  val payloadJson: String,
  val updatedAtIso: String,
  val updatedAtEpochMs: Long,
)

class SupabaseHttpException(
  val statusCode: Int,
  override val message: String,
) : Exception(message)

class SupabaseClient {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun signUp(
    baseUrl: String,
    anonKey: String,
    email: String,
    password: String,
  ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBase = CloudSyncConfig.normalizeBaseUrl(baseUrl)
      val body = buildJsonObject {
        put("email", JsonPrimitive(email.trim()))
        put("password", JsonPrimitive(password))
      }.toString()

      val responseText = request(
        method = "POST",
        urlStr = "$cleanBase/auth/v1/signup",
        anonKey = anonKey.trim(),
        accessToken = null,
        body = body,
      )
      val auth = json.decodeFromString<SupabaseAuthResult>(responseText)
      if (auth.accessToken.isBlank()) {
        throw SupabaseHttpException(
          statusCode = 200,
          message = "Account created — check your email to confirm, then tap Sign in.",
        )
      }
      auth
    }
  }

  suspend fun signIn(
    baseUrl: String,
    anonKey: String,
    email: String,
    password: String,
  ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBase = CloudSyncConfig.normalizeBaseUrl(baseUrl)
      val body = buildJsonObject {
        put("email", JsonPrimitive(email.trim()))
        put("password", JsonPrimitive(password))
      }.toString()

      val responseText = request(
        method = "POST",
        urlStr = "$cleanBase/auth/v1/token?grant_type=password",
        anonKey = anonKey.trim(),
        accessToken = null,
        body = body,
      )
      val auth = json.decodeFromString<SupabaseAuthResult>(responseText)
      if (auth.accessToken.isBlank() || auth.user?.id.isNullOrBlank()) {
        throw SupabaseHttpException(401, "Invalid email or password.")
      }
      auth
    }
  }

  suspend fun refreshSession(
    baseUrl: String,
    anonKey: String,
    refreshToken: String,
  ): Result<SupabaseAuthResult> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBase = CloudSyncConfig.normalizeBaseUrl(baseUrl)
      val body = buildJsonObject {
        put("refresh_token", JsonPrimitive(refreshToken))
      }.toString()

      val responseText = request(
        method = "POST",
        urlStr = "$cleanBase/auth/v1/token?grant_type=refresh_token",
        anonKey = anonKey.trim(),
        accessToken = null,
        body = body,
      )
      val auth = json.decodeFromString<SupabaseAuthResult>(responseText)
      if (auth.accessToken.isBlank()) {
        throw SupabaseHttpException(401, "Session expired — please sign in again.")
      }
      auth
    }
  }

  suspend fun upsertSnapshot(
    baseUrl: String,
    anonKey: String,
    accessToken: String,
    cloudUserId: String,
    payloadJson: String,
    updatedAtIso: String,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBase = CloudSyncConfig.normalizeBaseUrl(baseUrl)
      val body = buildSnapshotUpsertBody(cloudUserId, payloadJson, updatedAtIso)
      request(
        method = "POST",
        urlStr = "$cleanBase/rest/v1/ironset_user_snapshots?on_conflict=user_id",
        anonKey = anonKey.trim(),
        accessToken = accessToken,
        body = body,
        extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
      )
      Unit
    }
  }

  suspend fun fetchSnapshot(
    baseUrl: String,
    anonKey: String,
    accessToken: String,
    cloudUserId: String,
  ): Result<RemoteCloudSnapshot?> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBase = CloudSyncConfig.normalizeBaseUrl(baseUrl)
      val encodedId = URLEncoder.encode(cloudUserId, Charsets.UTF_8.name())
      val responseText = request(
        method = "GET",
        urlStr = "$cleanBase/rest/v1/ironset_user_snapshots?user_id=eq.$encodedId&select=payload,updated_at",
        anonKey = anonKey.trim(),
        accessToken = accessToken,
        body = null,
      )
      parseRemoteSnapshotResponse(responseText)
    }
  }

  internal fun buildSnapshotUpsertBody(
    cloudUserId: String,
    payloadJson: String,
    updatedAtIso: String,
  ): String {
    val payloadElement = json.parseToJsonElement(payloadJson)
    val wrapper = buildJsonObject {
      put("user_id", JsonPrimitive(cloudUserId))
      put("payload", payloadElement)
      put("updated_at", JsonPrimitive(updatedAtIso))
    }
    return json.encodeToString(JsonObject.serializer(), wrapper)
  }

  internal fun parseRemoteSnapshotResponse(rawResponse: String): RemoteCloudSnapshot? {
    val array = json.parseToJsonElement(rawResponse).jsonArray
    if (array.isEmpty()) return null
    val row = array[0].jsonObject
    val payloadObj = row["payload"] ?: return null
    val updatedAt = row["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val epochMs = runCatching { Instant.parse(updatedAt).toEpochMilli() }.getOrDefault(0L)
    return RemoteCloudSnapshot(
      payloadJson = payloadObj.toString(),
      updatedAtIso = updatedAt,
      updatedAtEpochMs = epochMs,
    )
  }

  private fun request(
    method: String,
    urlStr: String,
    anonKey: String,
    accessToken: String?,
    body: String?,
    extraHeaders: Map<String, String> = emptyMap(),
  ): String {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = 15_000
      readTimeout = 15_000
      setRequestProperty("apikey", anonKey)
      setRequestProperty("Accept", "application/json")
      if (!accessToken.isNullOrBlank()) {
        setRequestProperty("Authorization", "Bearer $accessToken")
      }
      if (body != null) {
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
      }
      extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
    }

    return try {
      if (body != null) {
        conn.outputStream.use { out ->
          out.write(body.toByteArray(Charsets.UTF_8))
        }
      }
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
      if (code !in 200..299) {
        throw SupabaseHttpException(code, extractErrorMessage(text, code))
      }
      text
    } finally {
      conn.disconnect()
    }
  }

  private fun extractErrorMessage(errorBody: String, statusCode: Int): String {
    if (errorBody.isBlank()) return "Cloud request failed (HTTP $statusCode)."
    return runCatching {
      val obj = json.parseToJsonElement(errorBody).jsonObject
      obj["error_description"]?.jsonPrimitive?.contentOrNull
        ?: obj["msg"]?.jsonPrimitive?.contentOrNull
        ?: obj["message"]?.jsonPrimitive?.contentOrNull
        ?: "Cloud request failed (HTTP $statusCode)."
    }.getOrElse { "Cloud request failed (HTTP $statusCode)." }
  }
}
