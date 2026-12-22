package app.marlboroadvance.mpvex.ultra

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import app.marlboroadvance.mpvex.MainActivity
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import kotlinx.coroutines.launch

class UltraLibraryActivity : ComponentActivity() {

    private var onPermissionResultCallback: ((Boolean) -> Unit)? = null

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants.values.any { it } || hasMediaReadPermission()
            onPermissionResultCallback?.invoke(granted)
            onPermissionResultCallback = null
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
            var libraryState by remember { mutableStateOf(UltraLibraryState(isLoading = true)) }
            var detailTarget by remember { mutableStateOf<UltraDetailTarget?>(null) }
            var selectedTab by remember { mutableIntStateOf(0) } // 0 = Home, 1 = Movies, 2 = Shows, 3 = Search
            var permissionDenied by remember { mutableStateOf(false) }

            suspend fun runScan(requestIfMissing: Boolean = true) {
                if (!hasMediaReadPermission()) {
                    if (requestIfMissing) {
                        libraryState = libraryState.copy(isLoading = true, errorMessage = null)
                        requestMediaPermissions { granted ->
                            if (granted) {
                                permissionDenied = false
                                scope.launch { runScan(requestIfMissing = false) }
                            } else {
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

                permissionDenied = false
                libraryState = libraryState.copy(isLoading = true, errorMessage = null)

                val result = runCatching {
                    UltraLibraryScanner.scanLibrary(
                        context = applicationContext,
                        enrichWithTmdb = true,
                        maxTmdbLookups = 50,
                        hideNonMediaClips = true,
                        requireMetadata = false
                    )
                }

                result.onSuccess { scanned ->
                    libraryState = scanned.copy(isLoading = false)
                    detailTarget = when (val current = detailTarget) {
                        is UltraDetailTarget.Movie -> {
                            val updated = scanned.movies.firstOrNull { it.uriString == current.item.uriString }
                            updated?.let { UltraDetailTarget.Movie(it) } ?: current
                        }
                        is UltraDetailTarget.Series -> {
                            val updated = scanned.series.firstOrNull { it.key == current.group.key }
                            updated?.let { UltraDetailTarget.Series(it) } ?: current
                        }
                        null -> null
                    }
                }.onFailure { err ->
                    libraryState = libraryState.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Library scan failed."
                    )
                }
            }

            LaunchedEffect(Unit) {
                runScan(requestIfMissing = true)
            }

            // Step-by-step Back Navigation: Detail -> Current Tab -> Home -> Exit
            BackHandler(enabled = detailTarget != null || selectedTab != 0) {
                when {
                    detailTarget != null -> detailTarget = null
                    selectedTab != 0 -> selectedTab = 0
                }
            }

            val currentDetail = detailTarget
            if (currentDetail != null) {
                UltraDetailScreen(
                    target = currentDetail,
                    onBack = { detailTarget = null },
                    onPlayMedia = { item -> launchMediaItem(item) },
                    onToggleWatched = { uri, watched ->
                        prefsStore.markCompleted(uri, watched)
                        scope.launch { runScan(requestIfMissing = false) }
                    },
                    onResetProgress = { uri ->
                        prefsStore.resetProgress(uri)
                        scope.launch { runScan(requestIfMissing = false) }
                    },
                    onApplyManualOverride = { key, meta ->
                        prefsStore.saveManualOverride(key, meta)
                        scope.launch { runScan(requestIfMissing = false) }
                    },
                    onClearManualOverride = { key ->
                        prefsStore.clearManualOverride(key)
                        scope.launch { runScan(requestIfMissing = false) }
                    },
                    onOpenInFileExplorer = { item ->
                        openInFileExplorer(item)
                    }
                )
            } else {
                UltraLibraryScreen(
                    state = libraryState,
                    selectedTab = selectedTab,
                    onSelectTab = { tab -> selectedTab = tab },
                    onOpenMovie = { movie -> detailTarget = UltraDetailTarget.Movie(movie) },
                    onPlayMedia = { item -> launchMediaItem(item) },
                    onOpenSeries = { group -> detailTarget = UltraDetailTarget.Series(group) },
                    onToggleWatchlist = { key ->
                        prefsStore.toggleWatchlist(key)
                        libraryState = libraryState.copy(
                            watchlistKeys = prefsStore.getWatchlistKeys()
                        )
                    },
                    onRescan = {
                        if (permissionDenied) {
                            openAppPermissionSettings()
                        } else {
                            scope.launch { runScan(requestIfMissing = true) }
                        }
                    },
                    onOpenSettings = { openMpvexSettings() }
                )
            }
        }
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

    private fun openAppPermissionSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        runCatching { startActivity(intent) }
    }

    private fun launchMediaItem(item: MediaItem) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            setDataAndType(Uri.parse(item.uriString), "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("title", item.tmdb?.title ?: item.displayTitle)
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

    private fun openMpvexSettings() {
        runCatching {
            startActivity(Intent(this, MainActivity::class.java))
        }
    }
}
