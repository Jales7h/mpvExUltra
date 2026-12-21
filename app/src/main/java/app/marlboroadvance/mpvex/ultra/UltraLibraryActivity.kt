package app.marlboroadvance.mpvex.ultra

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.reflect.Modifier

class UltraLibraryActivity : ComponentActivity() {

    private var onPermissionResultCallback: ((Boolean) -> Unit)? = null

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants.values.any { it } || hasMediaReadPermission()
            onPermissionResultCallback?.invoke(granted)
            onPermissionResultCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val scope = rememberCoroutineScope()
            var libraryState by remember { mutableStateOf(UltraLibraryState()) }
            var isLoading by remember { mutableStateOf(true) }
            var errorMessage by remember { mutableStateOf<String?>(null) }
            var selectedSeries by remember { mutableStateOf<SeriesGroup?>(null) }
            var selectedTab by remember { mutableIntStateOf(0) } // 0 = Home/Movies, 1 = Series, 2 = Search
            var permissionDenied by remember { mutableStateOf(false) }

            suspend fun runScan(requestIfMissing: Boolean = true) {
                if (!hasMediaReadPermission()) {
                    if (requestIfMissing) {
                        isLoading = true
                        requestMediaPermissions { granted ->
                            if (granted) {
                                permissionDenied = false
                                scope.launch { runScan(requestIfMissing = false) }
                            } else {
                                permissionDenied = true
                                isLoading = false
                                errorMessage = "Storage/video permission required to scan library."
                            }
                        }
                    } else {
                        permissionDenied = true
                        isLoading = false
                        errorMessage = "Storage/video permission required to scan library."
                    }
                    return
                }

                permissionDenied = false
                isLoading = true
                errorMessage = null

                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        scanLibraryWithAdapter(applicationContext)
                    }
                }

                result.onSuccess { scanned ->
                    if (scanned != null) {
                        libraryState = scanned
                        errorMessage = null
                    } else {
                        errorMessage = "Could not match UltraLibraryScanner entry point."
                    }
                    isLoading = false
                }.onFailure { err ->
                    isLoading = false
                    errorMessage = err.message ?: "Library scan failed."
                }
            }

            LaunchedEffect(Unit) {
                runScan(requestIfMissing = true)
            }

            // Hierarchical back flow:
            // Detail -> Series (1) -> Home/Movies (0) -> Exit app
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
                permissionDenied = permissionDenied,
                selectedSeries = selectedSeries,
                selectedTab = selectedTab,
                onSelectTab = { tab -> selectedTab = tab },
                onSelectSeries = { group -> selectedSeries = group },
                onClearSeries = {
                    selectedSeries = null
                    selectedTab = 1
                },
                onRescan = {
                    scope.launch { runScan(requestIfMissing = true) }
                },
                onOpenAppSettings = {
                    openAppPermissionSettings()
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

private fun scanLibraryWithAdapter(context: Context): UltraLibraryState? {
    val scanner = UltraLibraryScanner
    val methods = scanner.javaClass.methods
    val candidate = methods.firstOrNull { m ->
        !Modifier.isPrivate(m.modifiers) &&
            m.returnType == UltraLibraryState::class.java &&
            m.parameterTypes.size == 1 &&
            m.parameterTypes[0].isAssignableFrom(context.javaClass)
    } ?: return null

    return candidate.invoke(scanner, context) as? UltraLibraryState
}

@Composable
fun UltraLibraryHost(
    state: UltraLibraryState,
    isLoading: Boolean,
    errorMessage: String?,
    permissionDenied: Boolean,
    selectedSeries: SeriesGroup?,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onSelectSeries: (SeriesGroup) -> Unit,
    onClearSeries: () -> Unit,
    onRescan: () -> Unit,
    onOpenAppSettings: () -> Unit,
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
        val effectiveError = if (permissionDenied) {
            errorMessage ?: "Permission denied."
        } else {
            errorMessage
        }
        val effectiveState = state.copy(
            isLoading = isLoading,
            errorMessage = effectiveError
        )
        UltraLibraryScreen(
            state = effectiveState,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            onPlayMedia = onPlayMedia,
            onOpenSeries = onSelectSeries,
            onRescan = if (permissionDenied) onOpenAppSettings else onRescan,
            onOpenSettings = onOpenSettings,
            defaultGridColumns = 3
        )
    }
}
