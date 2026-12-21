package app.marlboroadvance.mpvex.ultra

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.reflect.Method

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
            var selectedTab by remember { mutableIntStateOf(0) }

            suspend fun runScan() {
                isLoading = true
                errorMessage = null
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        invokeScannerState(applicationContext)
                    }
                }
                result.onSuccess { scanned ->
                    if (scanned != null) {
                        libraryState = scanned
                        errorMessage = null
                    } else {
                        errorMessage = "Scanner method mismatch: check UltraLibraryScanner entry point"
                    }
                    isLoading = false
                }.onFailure { err ->
                    isLoading = false
                    errorMessage = err.message ?: "Library scan failed"
                }
            }

            LaunchedEffect(Unit) {
                runScan()
            }

            BackHandler(enabled = selectedSeries != null || selectedTab != 0) {
                when {
                    selectedSeries != null -> {
                        selectedSeries = null
                        selectedTab = 1
                    }
                    selectedTab == 2 -> selectedTab = 0
                    selectedTab == 1 -> selectedTab = 0
                }
            }

            UltraLibraryHost(
                state = libraryState,
                isLoading = isLoading,
                errorMessage = errorMessage,
                selectedSeries = selectedSeries,
                selectedTab = selectedTab,
                onSelectTab = { tab -> selectedTab = tab },
                onSelectSeries = { group -> selectedSeries = group },
                onClearSeries = {
                    selectedSeries = null
                    selectedTab = 1
                },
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

private fun invokeScannerState(context: Context): UltraLibraryState? {
    val scannerObj = UltraLibraryScanner
    val methods: Array<Method> = scannerObj.javaClass.methods
    val candidate = methods.firstOrNull { m ->
        m.returnType == UltraLibraryState::class.java &&
            m.parameterTypes.size == 1 &&
            m.parameterTypes[0].isAssignableFrom(context.javaClass)
    } ?: return null

    val invoked = candidate.invoke(scannerObj, context)
    return invoked as? UltraLibraryState
}

@Composable
fun UltraLibraryHost(
    state: UltraLibraryState,
    isLoading: Boolean,
    errorMessage: String?,
    selectedSeries: SeriesGroup?,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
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
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            onPlayMedia = onPlayMedia,
            onOpenSeries = onSelectSeries,
            onRescan = onRescan,
            onOpenSettings = onOpenSettings,
            defaultGridColumns = 3
        )
    }
}
