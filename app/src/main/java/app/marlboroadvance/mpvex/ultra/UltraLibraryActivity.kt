package app.marlboroadvance.mpvex.ultra

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class UltraLibraryActivity : ComponentActivity() {

    private lateinit var prefsStore: UltraPrefsStore
    private var libraryState by mutableStateOf(UltraLibraryState(isLoading = true))
    private var activeDetail by mutableStateOf<UltraDetailTarget?>(null)
    private var enrichEnabled by mutableStateOf(true)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (!granted) {
            Toast.makeText(
                this,
                "Storage permission required to scan local movies and shows",
                Toast.LENGTH_LONG
            ).show()
        }
        lifecycleScope.launch {
            refreshLibrary(enrichWithTmdb = enrichEnabled)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefsStore = UltraPrefsStore(this)

        val amoledScheme = darkColorScheme(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceVariant = Color(0xFF16161B),
            primary = Color(0xFF26C6DA),
            onPrimary = Color(0xFF000000),
            onBackground = Color(0xFFF5F5F7),
            onSurface = Color(0xFFF5F5F7)
        )

        setContent {
            MaterialTheme(colorScheme = amoledScheme) {
                val scope = rememberCoroutineScope()
                val currentDetail = activeDetail

                if (currentDetail != null) {
                    UltraDetailScreen(
                        target = currentDetail,
                        onBack = { activeDetail = null },
                        onPlayMedia = { item -> launchMpvPlayer(item) },
                        onToggleWatched = { uriString, watched ->
                            prefsStore.markCompleted(uriString, watched)
                            scope.launch { refreshLibrary(enrichWithTmdb = false) }
                        },
                        onResetProgress = { uriString ->
                            prefsStore.resetProgress(uriString)
                            scope.launch { refreshLibrary(enrichWithTmdb = false) }
                        },
                        onApplyManualOverride = { overrideKey, meta ->
                            val cleanMeta = meta.copy(isManualOverride = true)
                            prefsStore.saveManualOverride(overrideKey, cleanMeta)
                            applyOverrideToState(overrideKey, cleanMeta)
                        },
                        onClearManualOverride = { overrideKey ->
                            prefsStore.clearManualOverride(overrideKey)
                            clearOverrideFromState(overrideKey)
                            scope.launch { refreshLibrary(enrichWithTmdb = true) }
                        },
                        onOpenInFileExplorer = { item -> openInFileExplorer(item) }
                    )
                } else {
                    UltraLibraryScreen(
                        state = libraryState,
                        onRefresh = {
                            ensureStoragePermissionAndScan(forceTmdb = true)
                        },
                        onPlayMedia = { item -> launchMpvPlayer(item) },
                        onOpenMovieDetail = { movie ->
                            activeDetail = UltraDetailTarget.Movie(movie)
                        },
                        onOpenSeriesDetail = { group ->
                            activeDetail = UltraDetailTarget.Series(group)
                        }
                    )
                }
            }
        }

        ensureStoragePermissionAndScan(forceTmdb = true)
    }

    private fun ensureStoragePermissionAndScan(forceTmdb: Boolean) {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        val allGranted = required.all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            lifecycleScope.launch {
                refreshLibrary(enrichWithTmdb = forceTmdb || enrichEnabled)
            }
        } else {
            permissionLauncher.launch(required)
        }
    }

    private fun applyOverrideToState(overrideKey: String, meta: TmdbMeta) {
        val updatedMovies = libraryState.movies.map { movie ->
            if ("movie:${movie.uriString}" == overrideKey) movie.copy(tmdb = meta) else movie
        }
        val updatedSeries = libraryState.series.map { group ->
            if ("tv:${group.key}" == overrideKey) {
                group.copy(
                    title = meta.title,
                    tmdb = meta,
                    episodes = group.episodes.map { ep -> ep.copy(tmdb = meta) }
                )
            } else {
                group
            }
        }
        val updatedContinue = libraryState.continueWatching.map { item ->
            if ("movie:${item.uriString}" == overrideKey) item.copy(tmdb = meta) else item
        }

        libraryState = libraryState.copy(
            movies = updatedMovies,
            series = updatedSeries,
            continueWatching = updatedContinue
        )

        activeDetail = when (val current = activeDetail) {
            is UltraDetailTarget.Movie -> {
                if ("movie:${current.item.uriString}" == overrideKey) {
                    UltraDetailTarget.Movie(current.item.copy(tmdb = meta))
                } else {
                    current
                }
            }
            is UltraDetailTarget.Series -> {
                if ("tv:${current.group.key}" == overrideKey) {
                    UltraDetailTarget.Series(
                        current.group.copy(
                            title = meta.title,
                            tmdb = meta,
                            episodes = current.group.episodes.map { ep -> ep.copy(tmdb = meta) }
                        )
                    )
                } else {
                    current
                }
            }
            null -> null
        }
    }

    private fun clearOverrideFromState(overrideKey: String) {
        val updatedMovies = libraryState.movies.map { movie ->
            if ("movie:${movie.uriString}" == overrideKey && movie.tmdb?.isManualOverride == true) {
                movie.copy(tmdb = null)
            } else {
                movie
            }
        }
        val updatedSeries = libraryState.series.map { group ->
            if ("tv:${group.key}" == overrideKey && group.tmdb?.isManualOverride == true) {
                group.copy(tmdb = null)
            } else {
                group
            }
        }
        libraryState = libraryState.copy(movies = updatedMovies, series = updatedSeries)
    }

    private suspend fun refreshLibrary(enrichWithTmdb: Boolean) {
        libraryState = libraryState.copy(isLoading = true, errorMessage = null)
        val scanned = UltraLibraryScanner.scanLibrary(
            context = this,
            enrichWithTmdb = enrichWithTmdb
        )
        libraryState = scanned

        activeDetail = when (val current = activeDetail) {
            is UltraDetailTarget.Movie -> {
                scanned.movies.firstOrNull { it.uriString == current.item.uriString }
                    ?.let { UltraDetailTarget.Movie(it) }
                    ?: current
            }
            is UltraDetailTarget.Series -> {
                scanned.series.firstOrNull { it.key == current.group.key }
                    ?.let { UltraDetailTarget.Series(it) }
                    ?: current
            }
            null -> null
        }
    }

    private fun launchMpvPlayer(item: MediaItem) {
        val currentProgress = prefsStore.getProgress(item.uriString)
        val resumePos = currentProgress?.takeIf { it.isInProgress }?.positionMs ?: 0L
        prefsStore.saveProgress(
            uriString = item.uriString,
            positionMs = resumePos,
            durationMs = item.durationMs.coerceAtLeast(currentProgress?.durationMs ?: 0L),
            completed = currentProgress?.completed == true
        )

        val uri = Uri.parse(item.uriString)

        val directIntent = Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(
                packageName,
                "app.marlboroadvance.mpvex.ui.player.PlayerActivity"
            )
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            setPackage(packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        runCatching { startActivity(directIntent) }
            .onFailure { runCatching { startActivity(fallbackIntent) } }
    }

    private fun openInFileExplorer(item: MediaItem) {
        val uri = Uri.parse(item.uriString)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, "Open in file explorer")
        runCatching { startActivity(chooser) }
            .onFailure {
                Toast.makeText(this, "No file explorer available", Toast.LENGTH_SHORT).show()
            }
    }
}
