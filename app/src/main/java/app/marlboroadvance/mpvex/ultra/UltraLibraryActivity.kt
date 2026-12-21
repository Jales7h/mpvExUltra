package app.marlboroadvance.mpvex.ultra

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UltraLibraryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val scope = rememberCoroutineScope()
            var libraryState by remember { mutableStateOf(UltraLibraryState()) }
            var isLoading by remember { mutableStateOf(true) }
            var errorMessage by remember { mutableStateOf<String?>(null) }
            var selectedSeries by remember { mutableStateOf<SeriesGroup?>(null) }

            suspend fun runScan() {
                isLoading = true
                errorMessage = null
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        scanUltraLibrary(applicationContext)
                    }
                }
                result.onSuccess { scanned ->
                    libraryState = scanned
                    isLoading = false
                    errorMessage = null
                }.onFailure { err ->
                    isLoading = false
                    errorMessage = err.message ?: "Library scan failed"
                }
            }

            LaunchedEffect(Unit) {
                runScan()
            }

            UltraLibraryHost(
                state = libraryState,
                isLoading = isLoading,
                errorMessage = errorMessage,
                selectedSeries = selectedSeries,
                onSelectSeries = { group -> selectedSeries = group },
                onClearSeries = { selectedSeries = null },
                onRescan = {
                    scope.launch {
                        runScan()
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

    private fun launchMediaItem(item: MediaItem) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.uriString), "video/*")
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

private fun scanUltraLibrary(context: android.content.Context): UltraLibraryState {
    val scannerObj = UltraLibraryScanner
    val candidateNames = listOf("scan", "scanLibrary", "scanMedia", "loadLibrary")
    for (name in candidateNames) {
        val method = scannerObj.javaClass.methods.firstOrNull { m ->
            m.name == name && m.parameterTypes.size == 1 &&
                m.parameterTypes[0].isAssignableFrom(context.javaClass)
        }
        if (method != null) {
            val invoked = method.invoke(scannerObj, context)
            if (invoked is UltraLibraryState) {
                return invoked
            }
        }
    }
    return UltraLibraryState()
}

@Composable
fun UltraLibraryHost(
    state: UltraLibraryState,
    isLoading: Boolean,
    errorMessage: String?,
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
        val effectiveState = state.copy(
            isLoading = isLoading,
            errorMessage = errorMessage
        )
        UltraLibraryScreen(
            state = effectiveState,
            onPlayMedia = onPlayMedia,
            onOpenSeries = onSelectSeries,
            onRescan = onRescan,
            onOpenSettings = onOpenSettings,
            defaultGridColumns = 3
        )
    }
}
