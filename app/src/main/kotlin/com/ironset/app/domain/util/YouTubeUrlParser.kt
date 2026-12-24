package com.ironset.app.domain.util

object YouTubeUrlParser {
  private val PATTERNS = listOf(
    Regex("""(?:youtube\.com/watch\?.*v=)([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:youtu\.be/)([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:youtube\.com/shorts/)([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:youtube\.com/embed/)([a-zA-Z0-9_-]{11})"""),
    Regex("""(?:youtube\.com/live/)([a-zA-Z0-9_-]{11})"""),
  )

  fun extractVideoId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = url.trim()
    for (pattern in PATTERNS) {
      val match = pattern.find(trimmed)
      if (match != null) return match.groupValues[1]
    }
    return null
  }

  fun thumbnailUrl(url: String?): String? {
    val id = extractVideoId(url) ?: return null
    return "https://img.youtube.com/vi/$id/hqdefault.jpg"
  }

  fun normalizeUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isBlank()) return null
    return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }
}
