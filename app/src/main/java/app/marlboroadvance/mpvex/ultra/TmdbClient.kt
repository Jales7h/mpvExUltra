package app.marlboroadvance.mpvex.ultra

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TmdbClient {

    private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
    private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w780"

    // TMDb v4 Read Access Token (JWT)
    private const val DEFAULT_READ_ACCESS_TOKEN =
        "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiIyNGJjYzA0MDJmMDFjMWJiMjk3Nzc2NmNiODBiOTQ2YyIsIm5iZiI6MTc5NjIwOTc1My44NjcsInN1YiI6IjZiMGZmYzU5NmQzMWMxOWNkZTlkYTM0NSIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.ixXUtubPJhzD00tTLqIkWj3mP7N5IoxqEc1A14mbO3M"

    suspend fun searchMeta(
        query: String,
        kind: MediaKind,
        bearerToken: String = DEFAULT_READ_ACCESS_TOKEN
    ): TmdbMeta? = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        val token = bearerToken.trim()
        if (token.isBlank() || trimmedQuery.isBlank()) return@withContext null

        val endpoint = if (kind == MediaKind.SERIES_EPISODE) "tv" else "movie"
        val encoded = URLEncoder.encode(trimmedQuery, "UTF-8")
        val urlString = "https://api.themoviedb.org/3/search/$endpoint?query=$encoded"

        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            connectTimeout = 6000
            readTimeout = 6000
        }

        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null

            val first = results.getJSONObject(0)
            val id = first.optInt("id", -1)
            if (id == -1) return@withContext null

            val title = first.optString("title")
                .ifBlank { first.optString("name") }
                .ifBlank { trimmedQuery }

            val date = first.optString("release_date")
                .ifBlank { first.optString("first_air_date") }
            val year = date.take(4).ifBlank { null }

            val posterPath = first.optString("poster_path")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { "$IMAGE_BASE$it" }
            val backdropPath = first.optString("backdrop_path")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { "$BACKDROP_BASE$it" }
            val overview = first.optString("overview")
                .takeIf { it.isNotBlank() && it != "null" }
            val rating = first.optDouble("vote_average", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }

            TmdbMeta(
                id = id,
                title = title,
                posterPath = posterPath,
                backdropPath = backdropPath,
                overview = overview,
                voteAverage = rating,
                year = year
            )
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
