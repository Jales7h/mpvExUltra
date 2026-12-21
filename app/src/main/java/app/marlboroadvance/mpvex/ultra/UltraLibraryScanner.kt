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
        pattern = """(?i)\b(2160p|1080p|720p|480p|web-?dl|webrip|bluray|brrip|hdrip|hdcam|camrip|x264|x265|hevc|av1|aac|ddp5?\.?1|10bit|8bit|dual.?audio|hindi|eng|sub|esub|yts|rarbg|desiremovies|vegamovies|hdhub4u|mkvcinemas|psa|pahe|my|part|vol|volume)\b"""
    )
    private val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
    private val cameraClipRegex = Regex(
        pattern = """(?i)^(vid[_-]?\d{8}[_-]?\d{4,6}|img[_-]?\d{8}|pxl[_-]?\d{8}|screen[_-]?recording|record[_-]?\d{6}|whatsapp\s*video).*"""
    )
    private val genericFolders = setOf(
        "download", "downloads", "movies", "video", "videos", "dcim", "telegram", "0", "emulated", "storage"
    )

    fun cleanTitle(rawName: String): String {
        val noExt = rawName.substringBeforeLast('.', rawName)
        val normalized = noExt
            .replace('.', ' ')
            .replace('_', ' ')
            .replace('-', ' ')
        val cut = seasonEpisodeRegex.find(normalized)?.range?.first ?: normalized.length
        val cleaned = normalized.substring(0, cut)
            .replace(Regex("""[\[\](){}]"""), " ")
            .replace(noiseRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.isBlank()) return ""
        return cleaned.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                if (yearRegex.matches(token)) {
                    token
                } else {
                    token.lowercase(Locale.ROOT)
                        .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString() }
                }
            }
    }

    /**
     * Cuts trailing site/part noise and keeps the title up to the first 4-digit year
     * (when present), so queries like "Backrooms 2026 desiremovies my" become "Backrooms 2026".
     */
    fun buildSearchQuery(rawTitleOrFileName: String): String {
        val base = cleanTitle(rawTitleOrFileName)
        if (base.isBlank()) return ""

        val yearMatch = yearRegex.find(base)
        val upToYear = if (yearMatch != null) {
            base.substring(0, yearMatch.range.last + 1).trim()
        } else {
            base
        }

        val words = upToYear.split(" ").filter { it.isNotBlank() }
        val trimmedWords = if (yearMatch == null && words.size > 4) {
            words.take(4)
        } else {
            words
        }
        return trimmedWords.joinToString(" ").trim()
    }

    suspend fun scanLibrary(
        context: Context,
        enrichWithTmdb: Boolean = true,
        maxTmdbLookups: Int = 35,
        hideNonMediaClips: Boolean = true
    ): UltraLibraryState = withContext(Dispatchers.IO) {
        try {
            val prefsStore = UltraPrefsStore(context)
            val overrides = prefsStore.getAllManualOverrides()
            val progressMap = prefsStore.getAllProgress()

            val rawItems = queryMediaStore(context)
            if (rawItems.isEmpty()) {
                return@withContext UltraLibraryState(
                    isLoading = false,
                    movies = emptyList(),
                    series = emptyList(),
                    continueWatching = emptyList(),
                    errorMessage = null
                )
            }

            val withLocalState = rawItems.map { item ->
                val progress = progressMap[item.uriString]
                val overrideMeta = findOverride(item, overrides)
                item.copy(
                    progress = progress,
                    tmdb = overrideMeta ?: item.tmdb
                )
            }

            val enrichedItems = if (enrichWithTmdb) {
                enrichMetadata(withLocalState, maxTmdbLookups)
            } else {
                withLocalState
            }

            val movies = enrichedItems
                .filter { item ->
                    item.kind == MediaKind.MOVIE && (!hideNonMediaClips || !isNonMediaClip(item))
                }
                .sortedBy { (it.tmdb?.title ?: it.displayTitle).lowercase(Locale.ROOT) }

            val series = buildSeriesGroups(enrichedItems, overrides)

            val continueWatching = enrichedItems
                .filter { it.kind != MediaKind.OTHER && it.progress?.isInProgress == true }
                .sortedByDescending { it.progress?.lastPlayedEpochMs ?: 0L }

            UltraLibraryState(
                isLoading = false,
                movies = movies,
                series = series,
                continueWatching = continueWatching,
                errorMessage = null
            )
        } catch (e: Exception) {
            UltraLibraryState(
                isLoading = false,
                movies = emptyList(),
                series = emptyList(),
                continueWatching = emptyList(),
                errorMessage = e.message ?: "Failed to scan local library"
            )
        }
    }

    private fun findOverride(item: MediaItem, overrides: Map<String, TmdbMeta>): TmdbMeta? {
        overrides["movie:${item.uriString}"]?.let { return it }
        val sKey = item.seriesKey
        if (!sKey.isNullOrBlank()) {
            overrides["tv:$sKey"]?.let { return it }
        }
        return null
    }

    private fun isNonMediaClip(item: MediaItem): Boolean {
        if (item.kind == MediaKind.OTHER) return true
        val name = item.fileName.trim()
        if (cameraClipRegex.matches(name)) return true
        return item.durationMs in 1L until 180_000L && item.tmdb == null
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
                val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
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

                val kind = when {
                    cameraClipRegex.matches(fileName.trim()) -> MediaKind.OTHER
                    isSeries -> MediaKind.SERIES_EPISODE
                    else -> MediaKind.MOVIE
                }

                val title = cleanTitle(fileName).ifBlank { fileName.substringBeforeLast('.', fileName) }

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
            if (item.kind == MediaKind.OTHER) return@map item
            if (item.tmdb?.isManualOverride == true) return@map item

            val query = if (item.kind == MediaKind.SERIES_EPISODE && item.seriesKey != null) {
                buildSearchQuery(item.seriesKey.replace('_', ' '))
            } else {
                buildSearchQuery(item.displayTitle)
            }

            if (query.isBlank()) return@map item

            val cacheKey = "${if (item.kind == MediaKind.SERIES_EPISODE) "tv" else "movie"}:${query.lowercase(Locale.ROOT)}"

            val meta = when {
                cache.containsKey(cacheKey) -> cache[cacheKey]
                lookups >= maxLookups -> item.tmdb
                else -> {
                    lookups++
                    val fetched = TmdbClient.searchMeta(query = query, kind = item.kind)
                    val resolved = fetched ?: item.tmdb
                    cache[cacheKey] = resolved
                    resolved
                }
            }

            if (meta != null) item.copy(tmdb = meta) else item
        }
    }

    private fun buildSeriesGroups(
        items: List<MediaItem>,
        overrides: Map<String, TmdbMeta>
    ): List<SeriesGroup> {
        return items
            .filter { it.kind == MediaKind.SERIES_EPISODE && !it.seriesKey.isNullOrBlank() }
            .groupBy { it.seriesKey!! }
            .map { (key, episodes) ->
                val sorted = episodes.sortedWith(
                    compareBy<MediaItem> { it.seasonNumber ?: Int.MAX_VALUE }
                        .thenBy { it.episodeNumber ?: Int.MAX_VALUE }
                        .thenBy { it.displayTitle }
                )
                val overrideMeta = overrides["tv:$key"]
                val meta = overrideMeta ?: sorted.firstNotNullOfOrNull { it.tmdb }
                val title = meta?.title
                    ?: key.replace('_', ' ')
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .joinToString(" ") { token ->
                            token.lowercase(Locale.ROOT)
                                .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString() }
                        }

                SeriesGroup(
                    key = key,
                    title = title,
                    episodes = sorted.map { ep ->
                        if (overrideMeta != null && ep.tmdb?.isManualOverride != true) {
                            ep.copy(tmdb = overrideMeta)
                        } else {
                            ep
                        }
                    },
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
