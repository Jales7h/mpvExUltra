package app.marlboroadvance.mpvex.ultra

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UltraLibraryActivity : ComponentActivity() {

    private val _libraryState = MutableStateFlow(UltraLibraryState(isLoading = true))
    val libraryState: StateFlow<UltraLibraryState> = _libraryState.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val state by libraryState.collectAsState()
            val scope = rememberCoroutineScope()
            var selectedSeries by remember { mutableStateOf<SeriesGroup?>(null) }

            LaunchedEffect(Unit) {
                triggerLibraryScan()
            }

            UltraLibraryHost(
                state = state,
                selectedSeries = selectedSeries,
                onSelectSeries = { group -> selectedSeries = group },
                onClearSeries = { selectedSeries = null },
                onRescan = {
                    scope.launch {
                        triggerLibraryScan()
                    }
                },
                onPlayMedia = { item ->
                    launchMediaItem(item)
                },
                onOpenSettings = {
                    openUltraSettings()
                }
            )
        }
    }

    private suspend fun triggerLibraryScan() {
        _libraryState.value = _libraryState.value.copy(isLoading = true, errorMessage = null)
        val result = runCatching {
            UltraLibraryScanner.scan(applicationContext)
        }
        result.onSuccess { scanned ->
            _libraryState.value = scanned.copy(isLoading = false, errorMessage = null)
        }.onFailure { err ->
            _libraryState.value = _libraryState.value.copy(
                isLoading = false,
                errorMessage = err.message ?: "Library scan failed"
            )
        }
    }

    private fun launchMediaItem(item: MediaItem) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(android.net.Uri.parse(item.uriString), "video/*")
            setPackage(packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("title", item.tmdb?.title ?: item.displayTitle)
        }
        runCatching { startActivity(intent) }
    }

    private fun openUltraSettings() {
        runCatching {
            val clazz = Class.forName("app.marlboroadvance.mpvex.preferences.PreferencesActivity")
            startActivity(Intent(this, clazz))
        }
    }
}

@Composable
fun UltraLibraryHost(
    state: UltraLibraryState,
    selectedSeries: SeriesGroup?,
    onSelectSeries: (SeriesGroup) -> Unit,
    onClearSeries: () -> Unit,
    onRescan: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSettings: () -> Unit
) {
    if (selectedSeries != null) {
        UltraSeriesDetailScreen(
            group = selectedSeries,
            onBack = onClearSeries,
            onPlayEpisode = onPlayMedia
        )
    } else {
        UltraLibraryScreen(
            state = state,
            onPlayMedia = onPlayMedia,
            onOpenSeries = onSelectSeries,
            onRescan = onRescan,
            onOpenSettings = onOpenSettings,
            defaultGridColumns = 3
        )
    }
}
