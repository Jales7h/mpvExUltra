package app.marlboroadvance.mpvex.ultra

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object UltraLibraryScanner {

    private val seasonEpisodeRegex = Regex(
        pattern = """(?i)\b(?:s(\d{1,2})[._ -]?e(\d{1,3})|(\d{1,2})x(\d{1,3}))\b"""
    )
    private val episodeOnlyRegex = Regex(
        pattern = """(?i)\b(?:ep(?:isode)?[._ -]?|e)(\d{1,3})\b"""
    )
    private val seriesFolderRegex = Regex(
        pattern = """(?i)\b(season|s\d{1,2}|episodes?|anime|series)\b"""
    )
    private val noiseRegex = Regex(
        pattern = """(?i)\b(2160p|1080p|720p|480p|web-?dl|webrip|bluray|brrip|hdrip|x264|x265|hevc|av1|aac|ddp5?\.?1|10bit|dual.?audio|hindi|eng|sub|esub|yts|rarbg)\b"""
    )
    private val genericFolders = setOf(
        "download", "downloads", "movies", "video", "videos", "dcim", "telegram", "0", "emulated", "storage"
    )

    fun cleanTitle(rawName: String): String {
        val noExt = rawName.substringBeforeLast('.', rawName)
        val normalized = noExt.replace('.', ' ').replace('_', ' ')
        val cut = seasonEpisodeRegex.find(normalized)?.range?.first ?: normalized.length
        val cleaned = normalized.substring(0, cut)
            .replace(Regex("""[\[\]()]"""), " ")
            .replace(noiseRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.isBlank()) return ""
        return cleaned.lowercase(Locale.ROOT)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }

    suspend fun scanLibrary(
        context: Context,
        enrichWithTmdb: Boolean = true,
        maxTmdbLookups: Int = 25
    ): UltraLibraryState = withContext(Dispatchers.IO) {
        try {
            val rawItems = queryMediaStore(context)
            if (rawItems.isEmpty()) {
                return@withContext UltraLibraryState(
                    isLoading = false,
                    movies = emptyList(),
                    series = emptyList(),
                    errorMessage = null
                )
            }

            val enrichedItems = if (enrichWithTmdb) {
                enrichMetadata(rawItems, maxTmdbLookups)
            } else {
                rawItems
            }

            val movies = enrichedItems
                .filter { it.kind == MediaKind.MOVIE }
                .sortedBy { it.displayTitle.lowercase(Locale.ROOT) }

            val series = buildSeriesGroups(enrichedItems)

            UltraLibraryState(
                isLoading = false,
                movies = movies,
                series = series,
                errorMessage = null
            )
        } catch (e: Exception) {
            UltraLibraryState(
                isLoading = false,
                movies = emptyList(),
                series = emptyList(),
                errorMessage = e.message ?: "Failed to scan local library"
            )
        }
    }

    private fun queryMediaStore(context: Context): List<MediaItem> {
        val collection: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.RELATIVE_PATH
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
        val items = mutableListOf<MediaItem>()

        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val fileName = cursor.getString(nameCol) ?: continue
                val sizeBytes = cursor.getLong(sizeCol)
                val durationMs = cursor.getLong(durationCol)
                val relativePath = cursor.getString(pathCol).orEmpty()

                val contentUri = ContentUris.withAppendedId(collection, id)
                val folderName = extractMeaningfulFolder(relativePath)

                val seMatch = seasonEpisodeRegex.find(fileName)
                val epMatch = if (seMatch == null) episodeOnlyRegex.find(fileName) else null

                val season = seMatch?.let {
                    (it.groupValues[1].ifEmpty { it.groupValues[3] }).toIntOrNull()
                }
                val episode = when {
                    seMatch != null -> (seMatch.groupValues[2].ifEmpty { seMatch.groupValues[4] }).toIntOrNull()
                    epMatch != null -> epMatch.groupValues[1].toIntOrNull()
                    else -> null
                }

                val isSeries = season != null ||
                    episode != null ||
                    (folderName != null && seriesFolderRegex.containsMatchIn(folderName))

                val kind = if (isSeries) MediaKind.SERIES_EPISODE else MediaKind.MOVIE
                val title = cleanTitle(fileName).ifBlank { fileName }

                val seriesKey = if (isSeries) {
                    val base = folderName?.let { cleanTitle(it) }
                        ?.takeIf { it.isNotBlank() }
                        ?: title
                    base.lowercase(Locale.ROOT)
                        .replace(Regex("""[^a-z0-9]+"""), "_")
                        .trim('_')
                        .ifBlank { "series_$id" }
                } else {
                    null
                }

                items += MediaItem(
                    id = id.toString(),
                    uriString = contentUri.toString(),
                    fileName = fileName,
                    displayTitle = title,
                    kind = kind,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    seriesKey = seriesKey,
                    seasonNumber = season,
                    episodeNumber = episode
                )
            }
        }
        return items
    }

    private suspend fun enrichMetadata(
        items: List<MediaItem>,
        maxLookups: Int
    ): List<MediaItem> {
        val cache = HashMap<String, TmdbMeta?>()
        var lookups = 0

        return items.map { item ->
            val cacheKey = if (item.kind == MediaKind.SERIES_EPISODE && item.seriesKey != null) {
                "tv:${item.seriesKey}"
            } else {
                "movie:${item.displayTitle.lowercase(Locale.ROOT)}"
            }

            val meta = when {
                cache.containsKey(cacheKey) -> cache[cacheKey]
                lookups >= maxLookups -> null
                else -> {
                    lookups++
                    val query = if (item.kind == MediaKind.SERIES_EPISODE) {
                        cacheKey.removePrefix("tv:").replace('_', ' ')
                    } else {
                        item.displayTitle
                    }
                    val fetched = TmdbClient.searchMeta(query = query, kind = item.kind)
                    cache[cacheKey] = fetched
                    fetched
                }
            }

            if (meta != null) item.copy(tmdb = meta) else item
        }
    }

    private fun buildSeriesGroups(items: List<MediaItem>): List<SeriesGroup> {
        return items
            .filter { it.kind == MediaKind.SERIES_EPISODE && !it.seriesKey.isNullOrBlank() }
            .groupBy { it.seriesKey!! }
            .map { (key, episodes) ->
                val sorted = episodes.sortedWith(
                    compareBy<MediaItem> { it.seasonNumber ?: Int.MAX_VALUE }
                        .thenBy { it.episodeNumber ?: Int.MAX_VALUE }
                        .thenBy { it.displayTitle }
                )
                val meta = sorted.firstNotNullOfOrNull { it.tmdb }
                val title = meta?.title
                    ?: key.replace('_', ' ')
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

                SeriesGroup(
                    key = key,
                    title = title,
                    episodes = sorted,
                    tmdb = meta
                )
            }
            .sortedBy { it.title.lowercase(Locale.ROOT) }
    }

    private fun extractMeaningfulFolder(relativePath: String): String? {
        val parts = relativePath.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.lowercase(Locale.ROOT) !in genericFolders }
        return parts.lastOrNull()
    }
}
