package app.marlboroadvance.mpvex.ultra

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class UltraLibraryActivity : ComponentActivity() {

    private lateinit var prefsStore: UltraPrefsStore
    private var libraryState by mutableStateOf(UltraLibraryState(isLoading = true))
    private var activeDetail by mutableStateOf<UltraDetailTarget?>(null)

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
                            prefsStore.saveManualOverride(overrideKey, meta)
                            scope.launch { refreshLibrary(enrichWithTmdb = false) }
                        },
                        onClearManualOverride = { overrideKey ->
                            prefsStore.clearManualOverride(overrideKey)
                            scope.launch { refreshLibrary(enrichWithTmdb = true) }
                        },
                        onOpenInFileExplorer = { item -> openInFileExplorer(item) }
                    )
                } else {
                    UltraLibraryScreen(
                        state = libraryState,
                        onRefresh = {
                            scope.launch { refreshLibrary(enrichWithTmdb = true) }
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

        lifecycleScope.launch {
            refreshLibrary(enrichWithTmdb = true)
        }
    }

    private suspend fun refreshLibrary(enrichWithTmdb: Boolean) {
        libraryState = libraryState.copy(isLoading = true, errorMessage = null)
        val scanned = UltraLibraryScanner.scanLibrary(
            context = this,
            enrichWithTmdb = enrichWithTmdb
        )
        libraryState = scanned

        // Keep open detail target synchronized with fresh progress/overrides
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
