package app.marlboroadvance.mpvex.ultra

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.marlboroadvance.mpvex.BuildConfig
import app.marlboroadvance.mpvex.MainActivity
import app.marlboroadvance.mpvex.database.dao.PlaybackStateDao
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.koin.android.ext.android.getKoin
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.random.Random

private const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/Jalesh7Dh-dev/mpvExUltra/releases/latest"
private const val GITHUB_REPO_FALLBACK_URL = "https://github.com/Jalesh7Dh-dev/mpvExUltra"

private data class AutoUpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val releaseNotes: String
)

class UltraLibraryActivity : ComponentActivity() {

    private var onPermissionResultCallback: ((Boolean) -> Unit)? = null
    private var onFolderPickedCallback: ((String) -> Unit)? = null

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants.values.any { it } || hasMediaReadPermission()
            onPermissionResultCallback?.invoke(granted)
            onPermissionResultCallback = null
        }

    private val folderPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
            if (treeUri != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val resolvedPath = resolveTreeUriToPath(treeUri)
                if (!resolvedPath.isNullOrBlank()) {
                    onFolderPickedCallback?.invoke(resolvedPath)
                } else {
                    Toast.makeText(this, "Could not resolve folder path", Toast.LENGTH_SHORT).show()
                }
            }
            onFolderPickedCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        super.onCreate(savedInstanceState)

        val prefsStore = UltraPrefsStore(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val lifecycleOwner = LocalLifecycleOwner.current

            var libraryState by remember { mutableStateOf(UltraLibraryState(isLoading = true)) }
            var detailTarget by remember { mutableStateOf<UltraDetailTarget?>(null) }
            var showSettings by remember { mutableStateOf(false) }
            var selectedTab by remember { mutableIntStateOf(0) }
            var hasStoragePermission by remember { mutableStateOf(hasMediaReadPermission()) }
            var permissionDenied by remember { mutableStateOf(false) }
            var availableUpdate by remember { mutableStateOf<AutoUpdateInfo?>(null) }
            var showAllFilesAccessDialog by remember { mutableStateOf(false) }
            var hasPromptedAllFilesThisSession by remember { mutableStateOf(false) }

            var hideShortClips by remember { mutableStateOf(prefsStore.isHideNonMediaClips()) }
            var showRatings by remember { mutableStateOf(prefsStore.isShowRatings()) }
            var gridColumns by remember { mutableIntStateOf(prefsStore.getGridColumns()) }
            var adaptiveColorEnabled by remember { mutableStateOf(prefsStore.isAdaptiveColorEnabled()) }
            var accentThemeMode by remember { mutableStateOf(prefsStore.getAccentThemeMode()) }
            var glowIntensity by remember { mutableIntStateOf(prefsStore.getGlowIntensity()) }
            var glowStrengthPercent by remember { mutableIntStateOf(prefsStore.getGlowStrengthPercent()) }
            var customFolders by remember { mutableStateOf(prefsStore.getCustomFolders()) }
            var excludedFolders by remember { mutableStateOf(prefsStore.getExcludedFolders()) }
            var activeAccentColor by remember {
                mutableStateOf(resolvePresetAccent(prefsStore.getAccentThemeMode()))
            }
            val heroSessionSeed = rememberSaveable { Random.nextLong() }
            var hasScannedOnce by remember { mutableStateOf(false) }

            fun promptAllFilesIfMissing(force: Boolean = false) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                    if (force || !hasPromptedAllFilesThisSession) {
                        hasPromptedAllFilesThisSession = true
                        showAllFilesAccessDialog = true
                    }
                }
            }

            val availableFolders = remember(libraryState.movies, libraryState.series, libraryState.folders) {
                buildSet {
                    libraryState.movies.forEach {
                        if (it.folderPath.isNotBlank()) add(it.folderPath.trim().trim('/'))
                    }
                    libraryState.series.forEach { group ->
                        group.episodes.forEach {
                            if (it.folderPath.isNotBlank()) add(it.folderPath.trim().trim('/'))
                        }
                    }
                    libraryState.folders.forEach { group ->
                        if (group.path.isNotBlank()) add(group.path.trim().trim('/'))
                    }
                }.sortedBy { it.lowercase(Locale.ROOT) }
            }

            fun applyInstantWatchedState(uris: Set<String>, watched: Boolean) {
                if (uris.isEmpty()) return
                val now = System.currentTimeMillis()

                fun updateItem(item: MediaItem): MediaItem {
                    if (item.uriString !in uris) return item
                    val dur = item.durationMs.takeIf { it > 0L }
                        ?: item.progress?.durationMs?.takeIf { it > 0L }
                        ?: 1L
                    val newProgress = PlaybackProgress(
                        uriString = item.uriString,
                        positionMs = if (watched) dur else 0L,
                        durationMs = dur,
                        completed = watched,
                        lastPlayedEpochMs = now
                    )
                    return item.copy(progress = newProgress)
                }

                val updatedMovies = libraryState.movies.map(::updateItem)
                val updatedSeries = libraryState.series.map { group ->
                    group.copy(episodes = group.episodes.map(::updateItem))
                }
                val updatedContinue = if (watched) {
                    libraryState.continueWatching.filterNot { it.uriString in uris }
                } else {
                    libraryState.continueWatching.map(::updateItem)
                }

                libraryState = libraryState.copy(
                    movies = updatedMovies,
                    series = updatedSeries,
                    continueWatching = updatedContinue
                )

                detailTarget = when (val current = detailTarget) {
                    is UltraDetailTarget.Movie -> UltraDetailTarget.Movie(updateItem(current.item))
                    is UltraDetailTarget.Series -> UltraDetailTarget.Series(
                        current.group.copy(episodes = current.group.episodes.map(::updateItem))
                    )
                    null -> null
                }

                scope.launch(Dispatchers.IO) {
                    uris.forEach { uri ->
                        prefsStore.markCompleted(uri, watched)
                    }
                }
            }

            fun applyInstantResetProgress(uri: String) {
                if (uri.isBlank()) return

                fun clearItem(item: MediaItem): MediaItem {
                    return if (item.uriString == uri) item.copy(progress = null) else item
                }

                libraryState = libraryState.copy(
                    movies = libraryState.movies.map(::clearItem),
                    series = libraryState.series.map { group ->
                        group.copy(episodes = group.episodes.map(::clearItem))
                    },
                    continueWatching = libraryState.continueWatching.filterNot { it.uriString == uri }
                )

                detailTarget = when (val current = detailTarget) {
                    is UltraDetailTarget.Movie -> UltraDetailTarget.Movie(clearItem(current.item))
                    is UltraDetailTarget.Series -> UltraDetailTarget.Series(
                        current.group.copy(episodes = current.group.episodes.map(::clearItem))
                    )
                    null -> null
                }

                scope.launch(Dispatchers.IO) {
                    prefsStore.resetProgress(uri)
                }
            }

            suspend fun runScan(requestIfMissing: Boolean = true, forceFullDeepScan: Boolean = true) {
                if (!hasMediaReadPermission()) {
                    hasStoragePermission = false
                    if (requestIfMissing) {
                        libraryState = libraryState.copy(isLoading = true, errorMessage = null)
                        requestMediaPermissions { granted ->
                            if (granted) {
                                hasStoragePermission = true
                                permissionDenied = false
                                promptAllFilesIfMissing(force = false)
                                scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                            } else {
                                hasStoragePermission = false
                                permissionDenied = true
                                libraryState = libraryState.copy(
                                    isLoading = false,
                                    errorMessage = "Storage/video permission required to scan library."
                                )
                            }
                        }
                    } else {
                        permissionDenied = true
                        libraryState = libraryState.copy(
                            isLoading = false,
                            errorMessage = "Storage/video permission required to scan library."
                        )
                    }
                    return
                }

                hasStoragePermission = true
                permissionDenied = false
                promptAllFilesIfMissing(force = false)
                if (!hasScannedOnce) {
                    libraryState = libraryState.copy(isLoading = true, errorMessage = null)
                }

                val mpvStates = withContext(Dispatchers.IO) {
                    runCatching {
                        getKoin().get<PlaybackStateDao>().getAllPlaybackStates()
                    }.getOrDefault(emptyList())
                }

                val fastScan = runCatching {
                    UltraLibraryScanner.scanLibrary(
                        context = applicationContext,
                        enrichWithTmdb = false,
                        maxTmdbLookups = 0,
                        hideNonMediaClips = hideShortClips,
                        requireMetadata = false,
                        mpvPlaybackStates = mpvStates,
                        deepScan = false
                    )
                }.getOrNull()

                if (fastScan != null && (fastScan.movies.isNotEmpty() || fastScan.series.isNotEmpty() || !hasScannedOnce)) {
                    hasScannedOnce = true
                    libraryState = fastScan.copy(isLoading = false)
                    scope.launch(Dispatchers.IO) {
                        UltraImagePrefetcher.prefetchLibrary(applicationContext, fastScan)
                    }
                }

                if (!forceFullDeepScan) return

                scope.launch(Dispatchers.IO) {
                    val result = runCatching {
                        UltraLibraryScanner.scanLibrary(
                            context = applicationContext,
                            enrichWithTmdb = true,
                            maxTmdbLookups = 50,
                            hideNonMediaClips = hideShortClips,
                            requireMetadata = false,
                            mpvPlaybackStates = mpvStates,
                            deepScan = true,
                            onPartialUpdate = { partial ->
                                launch {
                                    UltraImagePrefetcher.prefetchLibrary(applicationContext, partial)
                                }
                                withContext(Dispatchers.Main) {
                                    hasScannedOnce = true
                                    libraryState = partial.copy(isLoading = false)
                                }
                            }
                        )
                    }

                    result.onSuccess { scanned ->
                        launch {
                            UltraImagePrefetcher.prefetchLibrary(applicationContext, scanned)
                        }
                        withContext(Dispatchers.Main) {
                            hasScannedOnce = true
                            libraryState = scanned.copy(isLoading = false)
                            detailTarget = when (val current = detailTarget) {
                                is UltraDetailTarget.Movie -> {
                                    val updated = scanned.movies.firstOrNull { it.uriString == current.item.uriString }
                                    updated?.let { UltraDetailTarget.Movie(it) }
                                }
                                is UltraDetailTarget.Series -> {
                                    val updated = scanned.series.firstOrNull { it.key == current.group.key }
                                    updated?.let { UltraDetailTarget.Series(it) }
                                }
                                null -> null
                            }
                        }
                    }.onFailure { err ->
                        if (libraryState.movies.isEmpty() && libraryState.series.isEmpty()) {
                            withContext(Dispatchers.Main) {
                                libraryState = libraryState.copy(
                                    isLoading = false,
                                    errorMessage = err.message ?: "Library scan failed."
                                )
                            }
                        }
                    }
                }
            }

            fun handleShareMedia(item: MediaItem) {
                runCatching {
                    val shareUri = UltraLibraryScanner.buildShareUri(this, item)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/*"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, "Share video"))
                }.onFailure {
                    Toast.makeText(this, "Unable to share file", Toast.LENGTH_SHORT).show()
                }
            }

            fun handleRenameMedia(item: MediaItem, newName: String) {
                scope.launch {
                    val (ok, _) = withContext(Dispatchers.IO) {
                        UltraLibraryScanner.renameMediaFile(applicationContext, item, newName)
                    }
                    if (ok) {
                        Toast.makeText(applicationContext, "Renamed", Toast.LENGTH_SHORT).show()
                        runScan(requestIfMissing = false, forceFullDeepScan = true)
                    } else if (!hasAllFilesAccess()) {
                        promptAllFilesIfMissing(force = true)
                    } else {
                        Toast.makeText(applicationContext, "Rename failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            fun handleDeleteMedia(item: MediaItem, closeDetail: Boolean = false) {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        UltraLibraryScanner.deleteMediaFile(applicationContext, item)
                    }
                    if (ok) {
                        Toast.makeText(applicationContext, "Deleted", Toast.LENGTH_SHORT).show()
                        if (closeDetail) detailTarget = null
                        runScan(requestIfMissing = false, forceFullDeepScan = true)
                    } else if (!hasAllFilesAccess()) {
                        promptAllFilesIfMissing(force = true)
                    } else {
                        Toast.makeText(applicationContext, "Delete failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            LaunchedEffect(Unit) {
                scope.launch {
                    val info = checkLatestGithubRelease(BuildConfig.VERSION_NAME)
                    val ignored = prefsStore.getIgnoredUpdateVersion()
                    if (info != null && !info.latestVersion.equals(ignored, ignoreCase = true)) {
                        availableUpdate = info
                    }
                }
                runScan(requestIfMissing = true, forceFullDeepScan = true)
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val nowHasPerm = hasMediaReadPermission()
                        val justGranted = !hasStoragePermission && nowHasPerm
                        hasStoragePermission = nowHasPerm
                        if (hasAllFilesAccess()) {
                            showAllFilesAccessDialog = false
                        }
                        if (nowHasPerm && (hasScannedOnce || justGranted)) {
                            permissionDenied = false
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            BackHandler(enabled = showSettings || detailTarget != null || selectedTab != 0) {
                when {
                    showSettings -> showSettings = false
                    detailTarget != null -> detailTarget = null
                    selectedTab != 0 -> selectedTab = 0
                }
            }

            val currentDetail = detailTarget
            when {
                showSettings -> {
                    UltraSettingsScreen(
                        hideShortClips = hideShortClips,
                        showRatings = showRatings,
                        gridColumns = gridColumns,
                        adaptiveColorEnabled = adaptiveColorEnabled,
                        accentThemeMode = accentThemeMode,
                        glowIntensity = glowIntensity,
                        glowStrengthPercent = glowStrengthPercent,
                        adaptiveAccentColor = activeAccentColor,
                        hasStoragePermission = hasStoragePermission,
                        customFolders = customFolders,
                        excludedFolders = excludedFolders,
                        availableFolders = availableFolders,
                        onBack = { showSettings = false },
                        onToggleHideShortClips = { enabled ->
                            hideShortClips = enabled
                            prefsStore.setHideNonMediaClips(enabled)
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onToggleShowRatings = { enabled ->
                            showRatings = enabled
                            prefsStore.setShowRatings(enabled)
                        },
                        onSelectGridColumns = { cols ->
                            gridColumns = cols
                            prefsStore.setGridColumns(cols)
                        },
                        onToggleAdaptiveColor = { enabled ->
                            adaptiveColorEnabled = enabled
                            prefsStore.setAdaptiveColorEnabled(enabled)
                        },
                        onSelectAccentThemeMode = { mode ->
                            accentThemeMode = mode
                            prefsStore.setAccentThemeMode(mode)
                        },
                        onSelectGlowIntensity = { level ->
                            glowIntensity = level
                            prefsStore.setGlowIntensity(level)
                            glowStrengthPercent = prefsStore.getGlowStrengthPercent()
                        },
                        onChangeGlowStrengthPercent = { percent ->
                            glowStrengthPercent = percent
                            prefsStore.setGlowStrengthPercent(percent)
                            glowIntensity = prefsStore.getGlowIntensity()
                        },
                        onAddCustomFolder = {
                            onFolderPickedCallback = { path ->
                                prefsStore.addCustomFolder(path)
                                customFolders = prefsStore.getCustomFolders()
                                scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                            }
                            folderPickerLauncher.launch(null)
                        },
                        onRemoveCustomFolder = { path ->
                            prefsStore.removeCustomFolder(path)
                            customFolders = prefsStore.getCustomFolders()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onAddExcludedFolder = {
                            onFolderPickedCallback = { path ->
                                val rootPath = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
                                if (path.trimEnd('/').equals(rootPath, ignoreCase = true)) {
                                    Toast.makeText(
                                        applicationContext,
                                        "Cannot exclude entire internal storage",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    prefsStore.addExcludedFolder(path)
                                    excludedFolders = prefsStore.getExcludedFolders()
                                    scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                                }
                            }
                            folderPickerLauncher.launch(null)
                        },
                        onExcludeFolderPath = { path ->
                            prefsStore.addExcludedFolder(path)
                            excludedFolders = prefsStore.getExcludedFolders()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onRemoveExcludedFolder = { path ->
                            prefsStore.removeExcludedFolder(path)
                            excludedFolders = prefsStore.getExcludedFolders()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onRescanLibrary = {
                            scope.launch { runScan(requestIfMissing = true, forceFullDeepScan = true) }
                        },
                        onClearMetadataCache = {
                            prefsStore.clearMetadataCaches()
                            UltraImagePrefetcher.clearSessionTracking()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onClearManualOverrides = {
                            prefsStore.clearAllManualOverrides()
                            UltraImagePrefetcher.clearSessionTracking()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onOpenStoragePermissions = { openAppPermissionSettings() },
                        onOpenPlayerSettings = { openPlayerSettings() }
                    )
                }

                currentDetail != null -> {
                    UltraDetailScreen(
                        target = currentDetail,
                        adaptiveColorEnabled = adaptiveColorEnabled,
                        accentThemeMode = accentThemeMode,
                        glowIntensity = glowIntensity,
                        glowStrengthPercent = glowStrengthPercent,
                        initialAccentColor = activeAccentColor,
                        onBack = { detailTarget = null },
                        onPlayMedia = { item ->
                            val seriesEpisodes = if (currentDetail is UltraDetailTarget.Series) {
                                currentDetail.group.episodes
                            } else {
                                null
                            }
                            launchMediaItem(item, seriesEpisodes)
                        },
                        onToggleWatched = { uri, watched ->
                            applyInstantWatchedState(setOf(uri), watched)
                        },
                        onResetProgress = { uri ->
                            applyInstantResetProgress(uri)
                        },
                        onApplyManualOverride = { key, meta ->
                            prefsStore.saveManualOverride(key, meta)
                            UltraImagePrefetcher.clearSessionTracking()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onClearManualOverride = { key ->
                            prefsStore.clearManualOverride(key)
                            UltraImagePrefetcher.clearSessionTracking()
                            scope.launch { runScan(requestIfMissing = false, forceFullDeepScan = true) }
                        },
                        onOpenInFileExplorer = { item ->
                            openInFileExplorer(item)
                        },
                        onRenameMedia = { item, newName -> handleRenameMedia(item, newName) },
                        onShareMedia = { item -> handleShareMedia(item) },
                        onDeleteMedia = { item ->
                            handleDeleteMedia(item, closeDetail = currentDetail is UltraDetailTarget.Movie)
                        }
                    )
                }

                else -> {
                    UltraLibraryScreen(
                        state = libraryState,
                        selectedTab = selectedTab,
                        showRatings = showRatings,
                        gridColumns = gridColumns,
                        adaptiveColorEnabled = adaptiveColorEnabled,
                        accentThemeMode = accentThemeMode,
                        glowIntensity = glowIntensity,
                        glowStrengthPercent = glowStrengthPercent,
                        hasStoragePermission = hasStoragePermission,
                        permissionDenied = permissionDenied,
                        heroSessionSeed = heroSessionSeed,
                        initialAccentColor = activeAccentColor,
                        onAccentColorChanged = { activeAccentColor = it },
                        onSelectTab = { tab -> selectedTab = tab },
                        onOpenMovie = { movie -> detailTarget = UltraDetailTarget.Movie(movie) },
                        onPlayMedia = { item ->
                            val matchingSeries = item.seriesKey?.let { key ->
                                libraryState.series.firstOrNull { it.key == key }
                            }
                            launchMediaItem(item, matchingSeries?.episodes)
                        },
                        onOpenSeries = { group -> detailTarget = UltraDetailTarget.Series(group) },
                        onToggleWatched = { uri, watched ->
                            applyInstantWatchedState(setOf(uri), watched)
                        },
                        onToggleSeriesWatched = { group, watched ->
                            applyInstantWatchedState(group.episodes.map { it.uriString }.toSet(), watched)
                        },
                        onRenameMedia = { item, newName -> handleRenameMedia(item, newName) },
                        onShareMedia = { item -> handleShareMedia(item) },
                        onDeleteMedia = { item -> handleDeleteMedia(item, closeDetail = false) },
                        onRescan = {
                            if (permissionDenied) {
                                openAppPermissionSettings()
                            } else {
                                scope.launch { runScan(requestIfMissing = true, forceFullDeepScan = true) }
                            }
                        },
                        onOpenSettings = { showSettings = true }
                    )
                }
            }

            if (showAllFilesAccessDialog) {
                AlertDialog(
                    onDismissRequest = { showAllFilesAccessDialog = false },
                    containerColor = Color(0xFF14151B),
                    title = {
                        Text(
                            text = "Allow All Files Access",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = "To rename or delete videos and series folders directly inside mpvExUltra, please turn on \"All files access\" for this app.",
                            color = Color(0xFFC8CAD4),
                            fontSize = 13.sp
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showAllFilesAccessDialog = false
                                openAllFilesAccessSettings()
                            }
                        ) {
                            Text(
                                text = "Allow",
                                color = activeAccentColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAllFilesAccessDialog = false }) {
                            Text(
                                text = "Later",
                                color = Color(0xFFC8CAD4)
                            )
                        }
                    }
                )
            }

            availableUpdate?.let { info ->
                AlertDialog(
                    onDismissRequest = { availableUpdate = null },
                    containerColor = Color(0xFF14151B),
                    title = {
                        Text(
                            text = "Update available (${info.latestVersion})",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column {
                            Text(
                                text = info.releaseNotes.ifBlank {
                                    "A new version of mpvExUltra is available on GitHub."
                                },
                                color = Color(0xFFC8CAD4),
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                TextButton(
                                    onClick = {
                                        prefsStore.setIgnoredUpdateVersion(info.latestVersion)
                                        availableUpdate = null
                                    }
                                ) {
                                    Text(
                                        text = "Don't show again",
                                        color = Color(0xFFFF7A7A),
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                availableUpdate = null
                                runCatching {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)))
                                }
                            }
                        ) {
                            Text(
                                text = "Download",
                                color = activeAccentColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { availableUpdate = null }) {
                            Text(
                                text = "Deny",
                                color = Color(0xFFC8CAD4)
                            )
                        }
                    }
                )
            }
        }
    }

    private suspend fun checkLatestGithubRelease(currentVersion: String): AutoUpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(GITHUB_LATEST_RELEASE_API)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "mpvExUltra-AutoUpdater")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "").trim()
                    val htmlUrl = json.optString("html_url", GITHUB_REPO_FALLBACK_URL)
                        .ifBlank { GITHUB_REPO_FALLBACK_URL }
                    val notes = json.optString("body", "").take(500).trim()
                    if (tag.isBlank() || !isRemoteNewer(currentVersion, tag)) return@runCatching null
                    AutoUpdateInfo(
                        latestVersion = tag,
                        releaseUrl = htmlUrl,
                        releaseNotes = notes
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

    private fun isRemoteNewer(current: String, remote: String): Boolean {
        val curParts = current.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val remParts = remote.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(curParts.size, remParts.size)
        for (i in 0 until maxLen) {
            val c = curParts.getOrElse(i) { 0 }
            val r = remParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun resolveTreeUriToPath(treeUri: Uri): String? {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parts = docId.split(":")
            val type = parts.getOrNull(0) ?: return null
            val rel = parts.getOrNull(1).orEmpty()
            if (type.equals("primary", ignoreCase = true)) {
                val root = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
                if (rel.isBlank()) root else "$root/$rel"
            } else {
                null
            }
        }.getOrNull()
    }

    private fun hasAllFilesAccess(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
    }

    private fun hasMediaReadPermission(): Boolean {
        val sdk = Build.VERSION.SDK_INT
        val hasStandard = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        val hasAllFiles = sdk >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
        return hasStandard || hasAllFiles
    }

    private fun requestMediaPermissions(onResult: (Boolean) -> Unit) {
        onPermissionResultCallback = onResult
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermissionLauncher.launch(permissions)
    }

    private fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(appIntent) }
                .onFailure {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }.onFailure {
                        openAppPermissionSettings()
                    }
                }
        } else {
            openAppPermissionSettings()
        }
    }

    private fun openAppPermissionSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        runCatching { startActivity(intent) }
    }

    private fun launchMediaItem(item: MediaItem, seriesEpisodes: List<MediaItem>? = null) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            setDataAndType(Uri.parse(item.uriString), "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("title", item.tmdb?.title ?: item.displayTitle)
            if (!seriesEpisodes.isNullOrEmpty() && seriesEpisodes.size > 1) {
                val uris = ArrayList<Uri>(seriesEpisodes.map { Uri.parse(it.uriString) })
                val idx = seriesEpisodes.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
                putParcelableArrayListExtra("playlist", uris)
                putExtra("playlist_index", idx)
            }
        }
        runCatching { startActivity(intent) }
    }

    private fun openInFileExplorer(item: MediaItem) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.uriString), "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(Intent.createChooser(intent, "Open with")) }
    }

    private fun openPlayerSettings() {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra("open_preferences", true)
            }
            startActivity(intent)
        }
    }
}
