package app.marlboroadvance.mpvex.ultra

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import app.marlboroadvance.mpvex.database.entities.PlaybackStateEntity
import app.marlboroadvance.mpvex.utils.media.MediaIdentifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

object UltraLibraryScanner {

    private const val MAX_CONCURRENT_LOOKUPS = 10
    private const val FIRST_BATCH_SIZE = 4

    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "m4v", "wmv", "flv", "ts", "m2ts", "3gp", "mpg", "mpeg", "rmvb"
    )

    private val defaultDeepScanFolders = listOf(
        "Movies", "Download", "Downloads", "Video", "Videos", "Telegram"
    )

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
        pattern = """(?i)\b(2160p|1080p|720p|480p|web-?dl|webrip|webhdrip|bluray|brrip|hdrip|hdcam|camrip|x264|x265|hevc|av1|aac|ddp5?\.?1|10bit|8bit|dual.?audio|hindi|eng|sub|esub|yts|rarbg|desiremovies|vegamovies|hdhub4u|mkvcinemas|psa|pahe|subsplease|erai-?raws|horriblesubs|judas|ember|animepahe|nyaa|bdremux|uncensored|my|part|vol|volume|org)\b"""
    )
    private val animeSignalRegex = Regex(
        pattern = """(?i)\b(anime|subsplease|erai-?raws|horriblesubs|judas|ember|animepahe|nyaa|bdremux|uncensored)\b"""
    )
    private val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
    private val cameraClipRegex = Regex(
        pattern = """(?i)^(vid[_-]?\d{8}[_-]?\d{4,6}|video[._ -]?\d{8}[._ -]?\d{4,6}|img[_-]?\d{8}|pxl[_-]?\d{8}|screen[_ -]?recording|record[_ -]?\d{6}|whatsapp[._ -]?video).*"""
    )
    private val excludedFolderRegex = Regex(
        pattern = """(?i)(^|/)(dcim|camera|screenshots?|screen[._ -]?recordings?|movies?/recordings?|reddit|v\.redd\.it|reddit_videos|whatsapp/media/whatsapp video)(/|$)"""
    )
    private val randomHashNameRegex = Regex(
        pattern = """(?i)^(?=[a-z0-9]{12,}$)(?=.*[a-z])(?=.*\d)[a-z0-9]+$"""
    )
    private val genericFolders = setOf(
        "download", "downloads", "movies", "video", "videos", "dcim", "telegram", "0", "emulated", "storage"
    )

    private data class LookupRequest(
        val cacheKey: String,
        val query: String,
        val kind: MediaKind,
        val sampleFileName: String
    )

    private data class ScannedRawItem(
        val item: MediaItem,
        val stablePath: String?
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
            .filter { token -> token.isNotBlank() }
            .joinToString(" ") { token ->
                if (yearRegex.matches(token)) {
                    token
                } else {
                    token.lowercase(Locale.ROOT)
                        .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString() }
                }
            }
    }

    fun buildSearchQuery(rawTitleOrFileName: String): String {
        val base = cleanTitle(rawTitleOrFileName)
        if (base.isBlank()) return ""

        val yearMatch = yearRegex.find(base)
        val upToYear = if (yearMatch != null) {
            base.substring(0, yearMatch.range.last + 1).trim()
        } else {
            base
        }

        val words = upToYear.split(" ").filter { word -> word.isNotBlank() }
        val trimmedWords = if (yearMatch == null && words.size > 4) {
            words.take(4)
        } else {
            words
        }
        return trimmedWords.joinToString(" ").trim()
    }

    fun resolveRealPath(context: Context, uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") return uri.path
        if (uri.scheme != "content") return null
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Video.Media.DATA),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { value -> value.isNotBlank() } else null
            }
        }.getOrNull()
    }

    fun buildShareUri(context: Context, item: MediaItem): Uri {
        val uri = Uri.parse(item.uriString)
        if (uri.scheme == "file") {
            val path = uri.path
            val file = if (path != null) File(path) else null
            if (file != null && file.exists()) {
                return runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                }.getOrDefault(uri)
            }
        }
        return uri
    }

    fun renameMediaFile(
        context: Context,
        item: MediaItem,
        newStemName: String
    ): Pair<Boolean, String?> {
        val trimmed = newStemName.trim()
        if (trimmed.isBlank()) return false to null

        val uri = Uri.parse(item.uriString)
        val realPath = resolveRealPath(context, item.uriString)

        // Series ke liye episode file ki jagah uske parent folder ko rename karo
        if (item.kind == MediaKind.SERIES_EPISODE && !realPath.isNullOrBlank()) {
            val oldFile = File(realPath)
            val oldDir = oldFile.parentFile
            val grandParent = oldDir?.parentFile
            if (oldDir != null &&
                grandParent != null &&
                oldDir.exists() &&
                oldDir.isDirectory &&
                oldDir.name.lowercase(Locale.ROOT) !in genericFolders
            ) {
                val newDir = File(grandParent, trimmed)
                if (oldDir.absolutePath == newDir.absolutePath) return true to item.uriString
                if (newDir.exists()) return false to null

                val renamedDir = runCatching { oldDir.renameTo(newDir) }.getOrDefault(false)
                if (renamedDir) {
                    val scanPaths = mutableListOf(oldDir.absolutePath, newDir.absolutePath)
                    runCatching {
                        newDir.walkTopDown().maxDepth(3).forEach { f ->
                            if (f.isFile && f.extension.lowercase(Locale.ROOT) in videoExtensions) {
                                scanPaths += f.absolutePath
                                val oldChildPath = f.absolutePath.replaceFirst(newDir.absolutePath, oldDir.absolutePath)
                                scanPaths += oldChildPath
                            }
                        }
                    }
                    runCatching {
                        MediaScannerConnection.scanFile(
                            context,
                            scanPaths.distinct().toTypedArray(),
                            null,
                            null
                        )
                    }

                    val newFile = File(newDir, oldFile.name)
                    val newUriStr = if (uri.scheme == "file") Uri.fromFile(newFile).toString() else item.uriString
                    val oldSeriesKey = item.seriesKey
                    val newSeriesBase = cleanTitle(trimmed).takeIf { it.isNotBlank() } ?: trimmed
                    val newSeriesKey = newSeriesBase.lowercase(Locale.ROOT)
                        .replace(Regex("""[^a-z0-9]+"""), "_")
                        .trim('_')

                    UltraPrefsStore(context).apply {
                        if (newUriStr != item.uriString) {
                            moveProgressKey(item.uriString, newUriStr)
                        }
                        if (!oldSeriesKey.isNullOrBlank() && newSeriesKey.isNotBlank() && oldSeriesKey != newSeriesKey) {
                            moveManualOverrideKey("tv:$oldSeriesKey", "tv:$newSeriesKey")
                        }
                    }
                    return true to newUriStr
                }
            }
        }

        val ext = item.fileName.substringAfterLast('.', "")
        val finalName = if (ext.isNotBlank() && !trimmed.endsWith(".$ext", ignoreCase = true)) {
            "$trimmed.$ext"
        } else {
            trimmed
        }

        // 1) Try direct File rename first (works when app has All Files Access / legacy storage)
        if (!realPath.isNullOrBlank()) {
            val oldFile = File(realPath)
            val parent = oldFile.parentFile
            if (oldFile.exists() && parent != null) {
                val newFile = File(parent, finalName)
                if (newFile.exists()) return false to null
                val renamed = runCatching { oldFile.renameTo(newFile) }.getOrDefault(false)
                if (renamed) {
                    runCatching {
                        MediaScannerConnection.scanFile(
                            context,
                            arrayOf(oldFile.absolutePath, newFile.absolutePath),
                            null,
                            null
                        )
                    }
                    val newUriStr = if (uri.scheme == "file") Uri.fromFile(newFile).toString() else item.uriString
                    UltraPrefsStore(context).apply {
                        moveProgressKey(item.uriString, newUriStr)
                        moveManualOverrideKey("movie:${item.uriString}", "movie:$newUriStr")
                    }
                    return true to newUriStr
                }
            }
        }

        // 2) Fallback: MediaStore content:// update (also resolves file:// URIs on Android 11+)
        val targetContentUri: Uri? = if (uri.scheme == "content") {
            uri
        } else if (!realPath.isNullOrBlank()) {
            runCatching {
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Video.Media._ID),
                    "${MediaStore.Video.Media.DATA} = ?",
                    arrayOf(realPath),
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            c.getLong(0)
                        )
                    } else null
                }
            }.getOrNull()
        } else null

        if (targetContentUri != null) {
            val updated = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, finalName)
                }
                context.contentResolver.update(targetContentUri, values, null, null) > 0
            }.getOrDefault(false)

            if (updated) {
                val newUriStr = targetContentUri.toString()
                if (newUriStr != item.uriString) {
                    UltraPrefsStore(context).apply {
                        moveProgressKey(item.uriString, newUriStr)
                        moveManualOverrideKey("movie:${item.uriString}", "movie:$newUriStr")
                    }
                }
                return true to newUriStr
            }
        }

        return false to null
    }

    fun deleteMediaFile(context: Context, item: MediaItem): Boolean {
        val uri = Uri.parse(item.uriString)
        var deleted = false

        val realPath = resolveRealPath(context, item.uriString)
        if (realPath != null && realPath.isNotBlank()) {
            val file = File(realPath)
            if (file.exists()) {
                deleted = runCatching { file.delete() }.getOrDefault(false)
                if (deleted) {
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
                    }
                }
            }
        }

        if (!deleted && uri.scheme == "content") {
            deleted = runCatching {
                context.contentResolver.delete(uri, null, null) > 0
            }.getOrDefault(false)
        } else if (deleted && uri.scheme == "content") {
            runCatching { context.contentResolver.delete(uri, null, null) }
        }

        if (deleted) {
            UltraPrefsStore(context).apply {
                resetProgress(item.uriString)
                clearManualOverride("movie:${item.uriString}")
            }
        }
        return deleted
    }

    suspend fun scanLibrary(
        context: Context,
        enrichWithTmdb: Boolean = true,
        maxTmdbLookups: Int = 50,
        hideNonMediaClips: Boolean = true,
        requireMetadata: Boolean = true,
        mpvPlaybackStates: List<PlaybackStateEntity> = emptyList(),
        deepScan: Boolean = enrichWithTmdb,
        onPartialUpdate: (suspend (UltraLibraryState) -> Unit)? = null
    ): UltraLibraryState = withContext(Dispatchers.IO) {
        try {
            val prefsStore = UltraPrefsStore(context)
            val overrides = prefsStore.getAllManualOverrides()
            val localProgressMap = prefsStore.getAllProgress()
            val customFolders = prefsStore.getCustomFolders()
            val storageRootAbs = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
            val normalizedExcluded = prefsStore.getExcludedFolders()
                .map { path -> normalizeFolderPath(path, storageRootAbs) }
                .filter { path -> path.isNotBlank() }
                .toSet()
            val mpvStateMap = mpvPlaybackStates.associateBy { state -> state.mediaTitle }
            val cachedTmdb = loadTmdbCache(context)

            val mediaStoreScanned = queryMediaStore(context)
            val combinedScanned = if (deepScan) {
                val existingPaths = mediaStoreScanned
                    .mapNotNull { scanned -> scanned.stablePath?.lowercase(Locale.ROOT) }
                    .toHashSet()
                val deepScanned = queryDeepFilesystem(
                    customFolders = customFolders,
                    excludedFolders = normalizedExcluded,
                    existingPaths = existingPaths
                )
                mediaStoreScanned + deepScanned
            } else {
                mediaStoreScanned
            }

            val rawScanned = if (normalizedExcluded.isEmpty()) {
                combinedScanned
            } else {
                combinedScanned.filterNot { scanned ->
                    isUserExcluded(scanned, normalizedExcluded, storageRootAbs)
                }
            }

            if (rawScanned.isEmpty()) {
                return@withContext UltraLibraryState(
                    isLoading = false,
                    movies = emptyList(),
                    series = emptyList(),
                    folders = emptyList(),
                    continueWatching = emptyList(),
                    watchlistKeys = emptySet(),
                    errorMessage = null
                )
            }

            val withLocalState = rawScanned.map { scanned ->
                val item = scanned.item
                val syncedProgress = resolveSyncedProgress(
                    item = item,
                    stablePath = scanned.stablePath,
                    localProgress = localProgressMap[item.uriString],
                    mpvStateMap = mpvStateMap
                )
                val overrideMeta = findOverride(item, overrides)
                val cacheKey = buildCacheKey(item)
                val fallbackMeta = overrideMeta ?: cachedTmdb[cacheKey]
                item.copy(
                    progress = syncedProgress,
                    tmdb = fallbackMeta
                )
            }

            val strictMetaFilter = enrichWithTmdb && requireMetadata

            val enrichedItems = if (enrichWithTmdb) {
                enrichMetadataProgressive(
                    context = context,
                    items = withLocalState,
                    cachedTmdb = cachedTmdb,
                    maxLookups = maxTmdbLookups,
                    onBatchReady = { updatedItems ->
                        if (onPartialUpdate != null) {
                            onPartialUpdate(
                                buildState(
                                    items = updatedItems,
                                    overrides = overrides,
                                    hideNonMediaClips = hideNonMediaClips,
                                    strictMetaFilter = strictMetaFilter
                                )
                            )
                        }
                    }
                )
            } else {
                withLocalState
            }

            buildState(
                items = enrichedItems,
                overrides = overrides,
                hideNonMediaClips = hideNonMediaClips,
                strictMetaFilter = strictMetaFilter
            )
        } catch (e: Exception) {
            UltraLibraryState(
                isLoading = false,
                movies = emptyList(),
                series = emptyList(),
                folders = emptyList(),
                continueWatching = emptyList(),
                watchlistKeys = emptySet(),
                errorMessage = e.message ?: "Failed to scan local library"
            )
        }
    }

    private fun buildState(
        items: List<MediaItem>,
        overrides: Map<String, TmdbMeta>,
        hideNonMediaClips: Boolean,
        strictMetaFilter: Boolean
    ): UltraLibraryState {
        val movies = items
            .filter { item ->
                item.kind == MediaKind.MOVIE &&
                    (!hideNonMediaClips || !isNonMediaClip(item)) &&
                    (!strictMetaFilter || item.tmdb != null)
            }
            .sortedBy { item -> (item.tmdb?.title ?: item.displayTitle).lowercase(Locale.ROOT) }

        val series = buildSeriesGroups(items, overrides)
            .filter { group -> !strictMetaFilter || group.tmdb != null }

        val matchedMovieIds = movies.map { item -> item.id }.toHashSet()
        val matchedSeriesKeys = series.map { group -> group.key }.toHashSet()
        val matchedEpisodeIds = series.flatMap { group -> group.episodes }.map { ep -> ep.id }.toHashSet()

        val unmatchedVideos = items.filter { item ->
            item.id !in matchedMovieIds && item.id !in matchedEpisodeIds
        }

        val folders = unmatchedVideos
            .groupBy { item ->
                val p = item.folderPath.trim('/').ifBlank { item.folderName.ifBlank { "Internal Storage" } }
                p.lowercase(Locale.ROOT)
            }
            .map { (key, list) ->
                val first = list.first()
                val displayName = first.folderName.ifBlank { "Internal Storage" }
                val displayPath = first.folderPath.trim('/').ifBlank { displayName }
                FolderGroup(
                    key = key,
                    name = displayName,
                    path = displayPath,
                    videos = list.sortedBy { video -> video.fileName.lowercase(Locale.ROOT) }
                )
            }
            .sortedBy { group -> group.name.lowercase(Locale.ROOT) }

        val continueWatching = items
            .filter { item ->
                item.kind != MediaKind.OTHER &&
                    item.progress?.isInProgress == true &&
                    (!strictMetaFilter || item.tmdb != null || item.seriesKey in matchedSeriesKeys)
            }
            .sortedByDescending { item -> item.progress?.lastPlayedEpochMs ?: 0L }

        return UltraLibraryState(
            isLoading = false,
            movies = movies,
            series = series,
            folders = folders,
            continueWatching = continueWatching,
            watchlistKeys = emptySet(),
            errorMessage = null
        )
    }

    private fun queryDeepFilesystem(
        customFolders: List<String>,
        excludedFolders: Set<String>,
        existingPaths: HashSet<String>
    ): List<ScannedRawItem> {
        val storageRoot = Environment.getExternalStorageDirectory()
        val roots = linkedSetOf<File>()

        customFolders.forEach { path ->
            val dir = File(path)
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                roots.add(dir)
            }
        }

        defaultDeepScanFolders.forEach { folderName ->
            val dir = File(storageRoot, folderName)
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                roots.add(dir)
            }
        }

        val items = mutableListOf<ScannedRawItem>()
        val rootAbs = storageRoot.absolutePath.trimEnd('/')

        for (root in roots) {
            val isCustomRoot = customFolders.any { folderPath ->
                root.absolutePath.startsWith(folderPath, ignoreCase = true)
            }
            runCatching {
                root.walkTopDown()
                    .maxDepth(8)
                    .onEnter { dir ->
                        val name = dir.name
                        val absLower = dir.absolutePath.lowercase(Locale.ROOT)
                        val dirRel = normalizeFolderPath(dir.absolutePath, rootAbs)
                        val isUserDirExcluded = dirRel.isNotBlank() && excludedFolders.any { ex ->
                            dirRel == ex || dirRel.startsWith("$ex/")
                        }
                        when {
                            isUserDirExcluded -> false
                            name.startsWith(".") -> false
                            absLower.contains("/android/data") || absLower.contains("/android/obb") -> false
                            File(dir, ".nomedia").exists() && !isCustomRoot -> false
                            else -> true
                        }
                    }
                    .forEach { file ->
                        if (!file.isFile) return@forEach
                        val ext = file.extension.lowercase(Locale.ROOT)
                        if (ext !in videoExtensions) return@forEach

                        val absPath = file.absolutePath
                        val absKey = absPath.lowercase(Locale.ROOT)
                        if (!existingPaths.add(absKey)) return@forEach

                        val relativePath = absPath
                            .removePrefix(rootAbs)
                            .trimStart('/')
                            .substringBeforeLast('/', "")

                        val fileUri = Uri.fromFile(file).toString()
                        val built = buildRawItem(
                            id = absKey.hashCode().toLong().and(0x7fffffffL).toString(),
                            uriString = fileUri,
                            fileName = file.name,
                            sizeBytes = file.length().coerceAtLeast(0L),
                            durationMs = 0L,
                            relativePath = relativePath,
                            stablePath = absPath
                        )
                        items += built
                    }
            }
        }
        return items
    }

    private fun normalizeFolderPath(rawPath: String, storageRootAbs: String): String {
        val cleanRoot = storageRootAbs.replace('\\', '/').trimEnd('/').lowercase(Locale.ROOT)
        var normalized = rawPath.trim().replace('\\', '/').lowercase(Locale.ROOT)
        if (cleanRoot.isNotBlank() && normalized.startsWith(cleanRoot)) {
            normalized = normalized.removePrefix(cleanRoot)
        }
        return normalized.trim('/').replace(Regex("/+"), "/")
    }

    private fun isUserExcluded(
        scanned: ScannedRawItem,
        excludedFolders: Set<String>,
        storageRootAbs: String
    ): Boolean {
        val relCandidate = normalizeFolderPath(scanned.item.folderPath, storageRootAbs)
        val rawStable = scanned.stablePath
        val stableParentCandidate = if (rawStable != null && rawStable.isNotBlank()) {
            normalizeFolderPath(rawStable.substringBeforeLast('/', ""), storageRootAbs)
        } else {
            ""
        }

        return excludedFolders.any { ex ->
            (relCandidate.isNotBlank() && (relCandidate == ex || relCandidate.startsWith("$ex/"))) ||
                (stableParentCandidate.isNotBlank() && (stableParentCandidate == ex || stableParentCandidate.startsWith("$ex/")))
        }
    }

    private fun buildRawItem(
        id: String,
        uriString: String,
        fileName: String,
        sizeBytes: Long,
        durationMs: Long,
        relativePath: String,
        stablePath: String?
    ): ScannedRawItem {
        val cleanRelPath = relativePath.trim().trim('/')
        val actualFolderName = cleanRelPath.substringAfterLast('/', "").ifBlank { "Internal Storage" }
        val folderName = extractMeaningfulFolder(cleanRelPath)
        val seMatch = seasonEpisodeRegex.find(fileName)
        val epMatch = if (seMatch == null) episodeOnlyRegex.find(fileName) else null

        val season = if (seMatch != null) {
            (seMatch.groupValues[1].ifEmpty { seMatch.groupValues[3] }).toIntOrNull()
        } else {
            null
        }
        val episode = when {
            seMatch != null -> (seMatch.groupValues[2].ifEmpty { seMatch.groupValues[4] }).toIntOrNull()
            epMatch != null -> epMatch.groupValues[1].toIntOrNull()
            else -> null
        }

        val isSeries = season != null ||
            episode != null ||
            (folderName != null && seriesFolderRegex.containsMatchIn(folderName))

        val isExcludedFolder = isExcludedPath(cleanRelPath)
        val kind = when {
            isCameraOrJunkName(fileName) || isExcludedFolder -> MediaKind.OTHER
            isSeries -> MediaKind.SERIES_EPISODE
            else -> MediaKind.MOVIE
        }

        val title = cleanTitle(fileName).ifBlank { fileName.substringBeforeLast('.', fileName) }

        val seriesKey = if (isSeries && !isExcludedFolder) {
            val base = if (folderName != null) {
                cleanTitle(folderName).takeIf { cleaned -> cleaned.isNotBlank() } ?: title
            } else {
                title
            }
            base.lowercase(Locale.ROOT)
                .replace(Regex("""[^a-z0-9]+"""), "_")
                .trim('_')
                .ifBlank { "series_$id" }
        } else {
            null
        }

        return ScannedRawItem(
            item = MediaItem(
                id = id,
                uriString = uriString,
                fileName = fileName,
                displayTitle = title,
                kind = kind,
                sizeBytes = sizeBytes,
                durationMs = durationMs,
                seriesKey = seriesKey,
                seasonNumber = season,
                episodeNumber = episode,
                folderName = actualFolderName,
                folderPath = cleanRelPath
            ),
            stablePath = stablePath
        )
    }

    private fun resolveSyncedProgress(
        item: MediaItem,
        stablePath: String?,
        localProgress: PlaybackProgress?,
        mpvStateMap: Map<String, PlaybackStateEntity>
    ): PlaybackProgress? {
        val identifier = if (stablePath != null && stablePath.isNotBlank()) {
            runCatching { MediaIdentifier.forLocalPath(stablePath) }.getOrNull()
        } else {
            null
        }
        val mpvState = (if (identifier != null) mpvStateMap[identifier] else null)
            ?: mpvStateMap[item.fileName]
            ?: mpvStateMap[item.displayTitle]

        if (mpvState == null) return localProgress

        val mpvPosMs = mpvState.lastPosition.coerceAtLeast(0).toLong() * 1000L
        val mpvTotalSec = (mpvState.lastPosition + mpvState.timeRemaining).coerceAtLeast(0)
        val durationMs = (mpvTotalSec.toLong() * 1000L).takeIf { value -> value > 0L }
            ?: item.durationMs.takeIf { value -> value > 0L }
            ?: localProgress?.durationMs
            ?: 0L

        val completed = when {
            localProgress?.completed == true -> true
            mpvState.hasBeenWatched -> true
            else -> false
        }

        if (mpvPosMs <= 0L && !completed) {
            return localProgress
        }

        return PlaybackProgress(
            uriString = item.uriString,
            positionMs = if (completed && durationMs > 0L) durationMs else mpvPosMs,
            durationMs = durationMs,
            completed = completed,
            lastPlayedEpochMs = localProgress?.lastPlayedEpochMs?.takeIf { ts -> ts > 0L }
                ?: System.currentTimeMillis()
        )
    }

    private fun buildCacheKey(item: MediaItem): String {
        val sKey = item.seriesKey
        val query = if (item.kind == MediaKind.SERIES_EPISODE && sKey != null && sKey.isNotBlank()) {
            buildSearchQuery(sKey.replace('_', ' '))
        } else {
            buildSearchQuery(item.displayTitle)
        }
        val prefix = if (item.kind == MediaKind.SERIES_EPISODE) "tv" else "movie"
        return "$prefix:${query.lowercase(Locale.ROOT)}"
    }

    private fun findOverride(item: MediaItem, overrides: Map<String, TmdbMeta>): TmdbMeta? {
        overrides["movie:${item.uriString}"]?.let { overrideMeta -> return overrideMeta }
        val sKey = item.seriesKey
        if (sKey != null && sKey.isNotBlank()) {
            overrides["tv:$sKey"]?.let { overrideMeta -> return overrideMeta }
        }
        return null
    }

    private fun isExcludedPath(relativePath: String): Boolean {
        val normalized = relativePath.trim().lowercase(Locale.ROOT)
        return normalized.isNotBlank() && excludedFolderRegex.containsMatchIn(normalized)
    }

    private fun isCameraOrJunkName(fileName: String): Boolean {
        val trimmed = fileName.trim()
        if (cameraClipRegex.matches(trimmed)) return true
        val stem = trimmed.substringBeforeLast('.', trimmed)
        return randomHashNameRegex.matches(stem)
    }

    private fun isNonMediaClip(item: MediaItem): Boolean {
        if (item.kind == MediaKind.OTHER) return true
        if (isCameraOrJunkName(item.fileName)) return true
        val stem = item.fileName.substringBeforeLast('.', item.fileName).trim()
        return item.durationMs in 1L until 180_000L && item.tmdb == null && !yearRegex.containsMatchIn(stem)
    }

    private fun queryMediaStore(context: Context): List<ScannedRawItem> {
        val collection: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.DATA
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
        val items = mutableListOf<ScannedRawItem>()
        val storageRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')

        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)
            val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val fileName = cursor.getString(nameCol) ?: continue
                val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                val relativePath = cursor.getString(pathCol).orEmpty()
                val dataPath = if (dataCol != -1) cursor.getString(dataCol) else null

                val stablePath = if (dataPath != null && dataPath.isNotBlank()) {
                    dataPath
                } else if (relativePath.isNotBlank()) {
                    val rel = "$relativePath$fileName".trimStart('/')
                    "$storageRoot/$rel"
                } else {
                    null
                }

                val contentUri = ContentUris.withAppendedId(collection, id)
                items += buildRawItem(
                    id = id.toString(),
                    uriString = contentUri.toString(),
                    fileName = fileName,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    relativePath = relativePath,
                    stablePath = stablePath
                )
            }
        }
        return items
    }

    private suspend fun enrichMetadataProgressive(
        context: Context,
        items: List<MediaItem>,
        cachedTmdb: LinkedHashMap<String, TmdbMeta>,
        maxLookups: Int,
        onBatchReady: (suspend (List<MediaItem>) -> Unit)?
    ): List<MediaItem> {
        val pendingByKey = LinkedHashMap<String, LookupRequest>()

        for (item in items) {
            if (pendingByKey.size >= maxLookups) break
            if (item.kind == MediaKind.OTHER) continue
            if (item.tmdb?.isManualOverride == true) continue

            val sKey = item.seriesKey
            val query = if (item.kind == MediaKind.SERIES_EPISODE && sKey != null && sKey.isNotBlank()) {
                buildSearchQuery(sKey.replace('_', ' '))
            } else {
                buildSearchQuery(item.displayTitle)
            }
            if (query.isBlank()) continue

            val cacheKey = "${if (item.kind == MediaKind.SERIES_EPISODE) "tv" else "movie"}:${query.lowercase(Locale.ROOT)}"
            if (cachedTmdb.containsKey(cacheKey) || pendingByKey.containsKey(cacheKey)) continue

            pendingByKey[cacheKey] = LookupRequest(
                cacheKey = cacheKey,
                query = query,
                kind = item.kind,
                sampleFileName = item.fileName
            )
        }

        if (pendingByKey.isEmpty()) {
            return applyCachedMeta(items, cachedTmdb)
        }

        val allRequests = pendingByKey.values.toList()
        val firstBatch = allRequests.take(FIRST_BATCH_SIZE)
        val remainingBatch = allRequests.drop(FIRST_BATCH_SIZE)
        val semaphore = Semaphore(MAX_CONCURRENT_LOOKUPS)

        suspend fun fetchBatch(batch: List<LookupRequest>): Boolean {
            if (batch.isEmpty()) return false
            val fetchedPairs = coroutineScope {
                batch.map { req ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val meta = fetchMetaForRequest(req)
                            req.cacheKey to meta
                        }
                    }
                }.awaitAll()
            }
            var dirty = false
            for ((key, meta) in fetchedPairs) {
                if (meta != null) {
                    cachedTmdb[key] = meta.copy(isManualOverride = false)
                    dirty = true
                }
            }
            return dirty
        }

        val firstDirty = fetchBatch(firstBatch)
        if (firstDirty) {
            saveTmdbCache(context, cachedTmdb)
            if (onBatchReady != null) {
                onBatchReady(applyCachedMeta(items, cachedTmdb))
            }
        }

        val restDirty = fetchBatch(remainingBatch)
        if (restDirty) {
            saveTmdbCache(context, cachedTmdb)
        }

        return applyCachedMeta(items, cachedTmdb)
    }

    private fun applyCachedMeta(
        items: List<MediaItem>,
        cachedTmdb: Map<String, TmdbMeta>
    ): List<MediaItem> {
        return items.map { item ->
            if (item.kind == MediaKind.OTHER || item.tmdb?.isManualOverride == true) {
                item
            } else {
                val cacheKey = buildCacheKey(item)
                val meta = cachedTmdb[cacheKey]
                if (meta != null) item.copy(tmdb = meta) else item
            }
        }
    }

    private suspend fun fetchMetaForRequest(req: LookupRequest): TmdbMeta? {
        var fetched = TmdbClient.searchMeta(query = req.query, kind = req.kind)
        if (fetched == null || (fetched.posterPath.isNullOrBlank() && fetched.backdropPath.isNullOrBlank())) {
            val noYearQuery = req.query.replace(yearRegex, " ").replace(Regex("""\s+"""), " ").trim()
            if (noYearQuery.isNotBlank() && noYearQuery != req.query) {
                val fallback = TmdbClient.searchMeta(query = noYearQuery, kind = req.kind)
                if (fallback != null) fetched = fallback
            }
        }

        val shouldTryAniList = req.kind == MediaKind.SERIES_EPISODE &&
            (fetched == null || (fetched.posterPath.isNullOrBlank() && fetched.backdropPath.isNullOrBlank())) &&
            (animeSignalRegex.containsMatchIn(req.query) || animeSignalRegex.containsMatchIn(req.sampleFileName))

        if (shouldTryAniList) {
            val aniQuery = req.query.replace(yearRegex, " ").replace(Regex("""\s+"""), " ").trim().ifBlank { req.query }
            val aniMeta = AniListClient.searchAnimeMeta(aniQuery)
            if (aniMeta != null) {
                fetched = aniMeta
            }
        }
        return fetched
    }

    private fun loadTmdbCache(context: Context): LinkedHashMap<String, TmdbMeta> {
        val prefs = context.getSharedPreferences("mpvex_ultra_tmdb_cache", Context.MODE_PRIVATE)
        val raw = prefs.getString("cache_json", null) ?: return LinkedHashMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = LinkedHashMap<String, TmdbMeta>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = root.optJSONObject(k) ?: continue
                val id = obj.optInt("id", Int.MIN_VALUE)
                if (id == Int.MIN_VALUE) continue
                val ratingRaw = if (obj.isNull("voteAverage")) Double.NaN else obj.optDouble("voteAverage", Double.NaN)
                map[k] = TmdbMeta(
                    id = id,
                    title = obj.optString("title", ""),
                    posterPath = obj.optString("posterPath").takeIf { value -> value.isNotBlank() && value != "null" },
                    backdropPath = obj.optString("backdropPath").takeIf { value -> value.isNotBlank() && value != "null" },
                    overview = obj.optString("overview").takeIf { value -> value.isNotBlank() && value != "null" },
                    voteAverage = ratingRaw.takeIf { value -> !value.isNaN() && value > 0.0 },
                    year = obj.optString("year").takeIf { value -> value.isNotBlank() && value != "null" },
                    isManualOverride = false
                )
            }
            map
        }.getOrElse { LinkedHashMap() }
    }

    private fun saveTmdbCache(context: Context, map: Map<String, TmdbMeta>) {
        val root = JSONObject()
        for ((k, meta) in map) {
            val obj = JSONObject().apply {
                put("id", meta.id)
                put("title", meta.title)
                put("posterPath", meta.posterPath ?: JSONObject.NULL)
                put("backdropPath", meta.backdropPath ?: JSONObject.NULL)
                put("overview", meta.overview ?: JSONObject.NULL)
                if (meta.voteAverage != null) put("voteAverage", meta.voteAverage) else put("voteAverage", JSONObject.NULL)
                put("year", meta.year ?: JSONObject.NULL)
            }
            root.put(k, obj)
        }
        context.getSharedPreferences("mpvex_ultra_tmdb_cache", Context.MODE_PRIVATE)
            .edit()
            .putString("cache_json", root.toString())
            .apply()
    }

    private fun buildSeriesGroups(
        items: List<MediaItem>,
        overrides: Map<String, TmdbMeta>
    ): List<SeriesGroup> {
        return items
            .filter { item -> item.kind == MediaKind.SERIES_EPISODE && !item.seriesKey.isNullOrBlank() }
            .groupBy { item -> item.seriesKey!! }
            .map { (key, episodes) ->
                val sorted = episodes.sortedWith(
                    compareBy<MediaItem> { ep -> ep.seasonNumber ?: Int.MAX_VALUE }
                        .thenBy { ep -> ep.episodeNumber ?: Int.MAX_VALUE }
                        .thenBy { ep -> ep.displayTitle }
                )
                val overrideMeta = overrides["tv:$key"]
                val meta = overrideMeta ?: sorted.firstNotNullOfOrNull { ep -> ep.tmdb }
                val title = meta?.title
                    ?: key.replace('_', ' ')
                        .split(" ")
                        .filter { token -> token.isNotBlank() }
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
            .sortedBy { group -> group.title.lowercase(Locale.ROOT) }
    }

    private fun extractMeaningfulFolder(relativePath: String): String? {
        val parts = relativePath.split('/')
            .map { part -> part.trim() }
            .filter { part -> part.isNotEmpty() && part.lowercase(Locale.ROOT) !in genericFolders }
        return parts.lastOrNull()
    }
}
