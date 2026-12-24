package com.ironset.app.data.cloud

import com.ironset.app.BuildConfig

/**
 * Play Store backend configuration injected at build time from `local.properties`
 * (`SUPABASE_URL` and `SUPABASE_ANON_KEY`) so end-users never see API keys or project URLs.
 *
 * See `local.properties.example` and `supabase/schema.sql`.
 */
object CloudSyncConfig {
  val DEFAULT_SUPABASE_URL: String get() = normalizeBaseUrl(BuildConfig.SUPABASE_URL)
  val DEFAULT_SUPABASE_ANON_KEY: String get() = BuildConfig.SUPABASE_ANON_KEY.trim()

  val isBuildConfigured: Boolean
    get() = isValidConfig(DEFAULT_SUPABASE_URL, DEFAULT_SUPABASE_ANON_KEY)

  fun normalizeBaseUrl(raw: String): String =
    raw.trim()
      .removeSuffix("/")
      .removeSuffix("/rest/v1")
      .removeSuffix("/auth/v1")

  fun isValidConfig(url: String, anonKey: String): Boolean {
    val cleanUrl = normalizeBaseUrl(url)
    return (cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) &&
      cleanUrl.contains(".") &&
      anonKey.trim().length >= 20
  }
}
