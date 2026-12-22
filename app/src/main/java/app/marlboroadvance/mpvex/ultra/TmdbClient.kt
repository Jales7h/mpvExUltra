package app.marlboroadvance.mpvex.ultra

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

object TmdbClient {

    private const val POSTER_BASE = "https://image.tmdb.org/t/p/w780"
    private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
    private const val PROFILE_BASE = "https://image.tmdb.org/t/p/w185"
    private const val STILL_BASE = "https://image.tmdb.org/t/p/w500"

    private const val CACHE_PREFS_NAME = "mpvex_ultra_tmdb_detail_cache"

    private const val DEFAULT_READ_ACCESS_TOKEN =
        "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiIyNGJjYzA0MDJmMDFjMWJiMjk3Nzc2NmNiODBiOTQ2YyIsIm5iZiI6MTc5NjIwOTc1My44NjcsInN1YiI6IjZiMGZmYzU5NmQzMWMxOWNkZTlkYTM0NSIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.ixXUtubPJhzD00tTLqIkWj3mP7N5IoxqEc1A14mbO3M"

    private val detailsMemoryCache = ConcurrentHashMap<String, TmdbDetails>()
    private val seasonMemoryCache = ConcurrentHashMap<String, List<TmdbEpisodeMeta>>()

    suspend fun searchMeta(
        query: String,
        kind: MediaKind,
        bearerToken: String = DEFAULT_READ_ACCESS_TOKEN
    ): TmdbMeta? = searchCandidates(query, kind, limit = 1, bearerToken = bearerToken).firstOrNull()

    suspend fun searchCandidates(
        query: String,
        kind: MediaKind,
        limit: Int = 12,
        bearerToken: String = DEFAULT_READ_ACCESS_TOKEN
    ): List<TmdbMeta> = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank() || limit <= 0) return@withContext emptyList()
        val endpoint = if (kind == MediaKind.SERIES_EPISODE) "tv" else "movie"
        val encoded = URLEncoder.encode(trimmedQuery, "UTF-8")
        val json = getJson("https://api.themoviedb.org/3/search/$endpoint?query=$encoded&include_adult=false", bearerToken)
            ?: return@withContext emptyList()
        val results = json.optJSONArray("results") ?: return@withContext emptyList()
        val count = minOf(results.length(), limit)
        val out = ArrayList<TmdbMeta>(count)
        for (i in 0 until count) {
            val obj = results.optJSONObject(i) ?: continue
            parseMeta(obj, trimmedQuery)?.let { out += it }
        }
        out
    }

    suspend fun fetchDetails(
        tmdbId: Int,
        kind: MediaKind,
        bearerToken: String = DEFAULT_READ_ACCESS_TOKEN
    ): TmdbDetails? = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext null
        val cacheKey = "${kind.name}:$tmdbId"
        detailsMemoryCache[cacheKey]?.let { return@withContext it }

        val endpoint = if (kind == MediaKind.SERIES_EPISODE) "tv" else "movie"
        val json = getJson(
            "https://api.themoviedb.org/3/$endpoint/$tmdbId?append_to_response=credits",
            bearerToken
        ) ?: return@withContext null

        val genresArray = json.optJSONArray("genres") ?: JSONArray()
        val genres = buildList {
            for (i in 0 until genresArray.length()) {
                val g = genresArray.optJSONObject(i)?.optString("name").orEmpty()
                if (g.isNotBlank()) add(g)
            }
        }

        val runtime = if (kind == MediaKind.SERIES_EPISODE) {
            val epRun = json.optJSONArray("episode_run_time")
            if (epRun != null && epRun.length() > 0) epRun.optInt(0).takeIf { it > 0 } else null
        } else {
            json.optInt("runtime", 0).takeIf { it > 0 }
        }

        val releaseDate = json.optString("release_date")
            .ifBlank { json.optString("first_air_date") }
            .takeIf { it.isNotBlank() && it != "null" }

        val rating = if (json.isNull("vote_average")) null else {
            json.optDouble("vote_average", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
        }

        val castArray = json.optJSONObject("credits")?.optJSONArray("cast") ?: JSONArray()
        val cast = buildList {
            val limit = minOf(castArray.length(), 15)
            for (i in 0 until limit) {
                val c = castArray.optJSONObject(i) ?: continue
                val id = c.optInt("id", -1)
                val name = c.optString("name").orEmpty()
                if (id == -1 || name.isBlank()) continue
                val profile = c.optString("profile_path")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "$PROFILE_BASE$it" }
                add(
                    CastMember(
                        id = id,
                        name = name,
                        character = c.optString("character").orEmpty(),
                        profilePath = profile
                    )
                )
            }
        }

        val seasonsArray = json.optJSONArray("seasons") ?: JSONArray()
        val seasons = buildList {
            if (kind == MediaKind.SERIES_EPISODE) {
                for (i in 0 until seasonsArray.length()) {
                    val s = seasonsArray.optJSONObject(i) ?: continue
                    val number = s.optInt("season_number", -1)
                    if (number < 0) continue
                    val epCount = s.optInt("episode_count", 0)
                    val poster = s.optString("poster_path")
                        .takeIf { it.isNotBlank() && it != "null" }
                        ?.let { "$POSTER_BASE$it" }
                    add(
                        TmdbSeasonSummary(
                            seasonNumber = number,
                            name = s.optString("name").ifBlank { "Season $number" },
                            episodeCount = epCount,
                            posterPath = poster
                        )
                    )
                }
            }
        }

        val parsed = TmdbDetails(
            id = tmdbId,
            genres = genres,
            runtimeMinutes = runtime,
            releaseDate = releaseDate,
            voteAverage = rating,
            cast = cast,
            seasons = seasons
        )
        detailsMemoryCache[cacheKey] = parsed
        parsed
    }

    suspend fun fetchSeasonEpisodes(
        tvId: Int,
        seasonNumber: Int,
        bearerToken: String = DEFAULT_READ_ACCESS_TOKEN,
        context: Context? = null
    ): List<TmdbEpisodeMeta> = withContext(Dispatchers.IO) {
        if (tvId <= 0 || seasonNumber < 0) return@withContext emptyList()
        val cacheKey = "season_${tvId}_$seasonNumber"

        seasonMemoryCache[cacheKey]?.let { return@withContext it }

        if (context != null) {
            val diskCached = loadSeasonCache(context, cacheKey)
            if (diskCached.isNotEmpty()) {
                seasonMemoryCache[cacheKey] = diskCached
                return@withContext diskCached
            }
        }

        val json = getJson(
            "https://api.themoviedb.org/3/tv/$tvId/season/$seasonNumber",
            bearerToken
        ) ?: return@withContext emptyList()
        val episodes = json.optJSONArray("episodes") ?: return@withContext emptyList()
        val parsed = buildList {
            for (i in 0 until episodes.length()) {
                val e = episodes.optJSONObject(i) ?: continue
                val epNum = e.optInt("episode_number", -1)
                if (epNum < 0) continue
                val still = e.optString("still_path")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "$STILL_BASE$it" }
                val rating = if (e.isNull("vote_average")) null else {
                    e.optDouble("vote_average", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
                }
                add(
                    TmdbEpisodeMeta(
                        seasonNumber = seasonNumber,
                        episodeNumber = epNum,
                        name = e.optString("name").ifBlank { "Episode $epNum" },
                        overview = e.optString("overview").takeIf { it.isNotBlank() && it != "null" },
                        airDate = e.optString("air_date").takeIf { it.isNotBlank() && it != "null" },
                        runtimeMinutes = e.optInt("runtime", 0).takeIf { it > 0 },
                        voteAverage = rating,
                        stillPath = still
                    )
                )
            }
        }

        if (parsed.isNotEmpty()) {
            seasonMemoryCache[cacheKey] = parsed
            if (context != null) {
                saveSeasonCache(context, cacheKey, parsed)
            }
        }
        parsed
    }

    private fun loadSeasonCache(context: Context, key: String): List<TmdbEpisodeMeta> {
        val raw = context.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ratingRaw = if (obj.isNull("voteAverage")) Double.NaN else obj.optDouble("voteAverage", Double.NaN)
                    val runtimeRaw = if (obj.isNull("runtimeMinutes")) 0 else obj.optInt("runtimeMinutes", 0)
                    add(
                        TmdbEpisodeMeta(
                            seasonNumber = obj.optInt("seasonNumber", 0),
                            episodeNumber = obj.optInt("episodeNumber", 0),
                            name = obj.optString("name", ""),
                            overview = obj.optString("overview").takeIf { it.isNotBlank() && it != "null" },
                            airDate = obj.optString("airDate").takeIf { it.isNotBlank() && it != "null" },
                            runtimeMinutes = runtimeRaw.takeIf { it > 0 },
                            voteAverage = ratingRaw.takeIf { !it.isNaN() && it > 0.0 },
                            stillPath = obj.optString("stillPath").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveSeasonCache(context: Context, key: String, list: List<TmdbEpisodeMeta>) {
        val arr = JSONArray()
        for (ep in list) {
            val obj = JSONObject().apply {
                put("seasonNumber", ep.seasonNumber)
                put("episodeNumber", ep.episodeNumber)
                put("name", ep.name)
                put("overview", ep.overview ?: JSONObject.NULL)
                put("airDate", ep.airDate ?: JSONObject.NULL)
                if (ep.runtimeMinutes != null) put("runtimeMinutes", ep.runtimeMinutes) else put("runtimeMinutes", JSONObject.NULL)
                if (ep.voteAverage != null) put("voteAverage", ep.voteAverage) else put("voteAverage", JSONObject.NULL)
                put("stillPath", ep.stillPath ?: JSONObject.NULL)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, arr.toString())
            .apply()
    }

    private fun getJson(urlString: String, bearerToken: String): JSONObject? {
        val token = bearerToken.trim()
        if (token.isBlank()) return null
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            connectTimeout = 7000
            readTimeout = 7000
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(body)
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun parseMeta(obj: JSONObject, fallbackTitle: String): TmdbMeta? {
        val id = obj.optInt("id", -1)
        if (id == -1) return null
        val title = obj.optString("title")
            .ifBlank { obj.optString("name") }
            .ifBlank { fallbackTitle }
        val date = obj.optString("release_date").ifBlank { obj.optString("first_air_date") }
        val year = date.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
        val posterPath = obj.optString("poster_path")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.let { if (it.startsWith("http")) it else "$POSTER_BASE$it" }
        val backdropPath = obj.optString("backdrop_path")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.let { if (it.startsWith("http")) it else "$BACKDROP_BASE$it" }
        val overview = obj.optString("overview").takeIf { it.isNotBlank() && it != "null" }
        val rating = if (obj.isNull("vote_average")) null else {
            obj.optDouble("vote_average", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
        }
        return TmdbMeta(
            id = id,
            title = title,
            posterPath = posterPath,
            backdropPath = backdropPath,
            overview = overview,
            voteAverage = rating,
            year = year,
            isManualOverride = false
        )
    }
}
