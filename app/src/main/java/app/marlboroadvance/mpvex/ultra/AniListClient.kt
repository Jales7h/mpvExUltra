package app.marlboroadvance.mpvex.ultra

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object AniListClient {

    private const val ENDPOINT = "https://graphql.anilist.co"
    private const val QUERY = """
        query (${'$'}search: String) {
          Media(search: ${'$'}search, type: ANIME, sort: SEARCH_MATCH) {
            id
            seasonYear
            averageScore
            description(asHtml: false)
            bannerImage
            coverImage {
              extraLarge
              large
            }
            title {
              english
              romaji
              native
            }
          }
        }
    """.trimIndent()

    suspend fun searchAnimeMeta(query: String): TmdbMeta? = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.isBlank()) return@withContext null

        runCatching {
            val payload = JSONObject().apply {
                put("query", QUERY)
                put("variables", JSONObject().apply { put("search", cleaned) })
            }.toString()

            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                if (conn.responseCode !in 200..299) return@runCatching null

                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val media = JSONObject(body)
                    .optJSONObject("data")
                    ?.optJSONObject("Media")
                    ?: return@runCatching null

                val aniId = media.optInt("id", -1)
                if (aniId <= 0) return@runCatching null

                val titleObj = media.optJSONObject("title")
                val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: titleObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: cleaned

                val coverObj = media.optJSONObject("coverImage")
                val posterUrl = coverObj?.optString("extraLarge")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: coverObj?.optString("large")?.takeIf { it.isNotBlank() && it != "null" }
                val bannerUrl = media.optString("bannerImage")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: posterUrl

                val overview = media.optString("description")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.replace(Regex("<[^>]*>"), " ")
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()

                val avgScore = media.optInt("averageScore", -1)
                val rating = if (avgScore > 0) avgScore / 10.0 else null
                val year = media.optInt("seasonYear", -1).takeIf { it > 0 }?.toString()

                TmdbMeta(
                    id = -aniId, // Negative ID prevents TMDB ID collision
                    title = title,
                    posterPath = posterUrl,
                    backdropPath = bannerUrl,
                    overview = overview,
                    voteAverage = rating,
                    year = year,
                    isManualOverride = false
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
internal fun resolveArtworkUrl(pathOrUrl: String?, tmdbSize: String = "w500"): String? {
    val raw = pathOrUrl?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
    if (raw.startsWith("http://") || raw.startsWith("https://")) {
        return raw
    }
    val normalizedPath = if (raw.startsWith("/")) raw else "/$raw"
    return "https://image.tmdb.org/t/p/$tmdbSize$normalizedPath"
}
internal fun isAniListMeta(meta: TmdbMeta?): Boolean = (meta?.id ?: 0) < 0

internal suspend fun fetchDetailsSafely(
    meta: TmdbMeta?,
    tmdbFetch: suspend (Int) -> TmdbMeta?
): TmdbMeta? {
    if (meta == null) return null
    if (isAniListMeta(meta)) return meta
    return runCatching { tmdbFetch(meta.id) }.getOrNull() ?: meta
}
