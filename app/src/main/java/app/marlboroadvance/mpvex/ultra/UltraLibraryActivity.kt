package app.marlboroadvance.mpvex.ultra

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

class UltraLibraryActivity : ComponentActivity() {

    private var libraryState by mutableStateOf(UltraLibraryState(isLoading = true))
    private var selectedSeries by mutableStateOf<SeriesGroup?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                val currentSeries = selectedSeries

                if (currentSeries != null) {
                    SeriesEpisodesScreen(
                        group = currentSeries,
                        onBack = { selectedSeries = null },
                        onPlayMedia = { item -> launchMpvPlayer(item) }
                    )
                } else {
                    UltraLibraryScreen(
                        state = libraryState,
                        onRefresh = {
                            scope.launch { refreshLibrary(enrichWithTmdb = true) }
                        },
                        onPlayMedia = { item -> launchMpvPlayer(item) },
                        onOpenSeries = { group -> selectedSeries = group }
                    )
                }
            }
        }

        refreshLibraryInitial()
    }

    private fun refreshLibraryInitial() {
        lifecycleScopeSafeLaunch {
            refreshLibrary(enrichWithTmdb = true)
        }
    }

    private fun lifecycleScopeSafeLaunch(block: suspend () -> Unit) {
        val scope = androidx.lifecycle.LifecycleOwner::class.java
        // ComponentActivity has lifecycleScope via androidx.lifecycle.lifecycleScope
        val owner = this as androidx.lifecycle.LifecycleOwner
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob()
        ).launch {
            if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.INITIALIZED)) {
                block()
            }
        }
    }

    private suspend fun refreshLibrary(enrichWithTmdb: Boolean) {
        libraryState = libraryState.copy(isLoading = true, errorMessage = null)
        libraryState = UltraLibraryScanner.scanLibrary(
            context = this,
            enrichWithTmdb = enrichWithTmdb
        )
    }

    private fun launchMpvPlayer(item: MediaItem) {
        val uri = Uri.parse(item.uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            setPackage(packageName) // mpvExUltra (.ultra) ke andar hi kholega
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        runCatching { startActivity(intent) }
            .onFailure { runCatching { startActivity(fallbackIntent) } }
    }
}
@Composable
fun SeriesEpisodesScreen(
    group: SeriesGroup,
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit
) {
    androidx.compose.material3.Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { androidx.compose.material3.Text(group.title) },
                navigationIcon = {
                    androidx.compose.material3.TextButton(onClick = onBack) {
                        androidx.compose.material3.Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            items(group.episodes, key = { it.id }) { ep ->
                val seasonTag = ep.seasonNumber?.let { "S${it.toString().padStart(2, '0')}" } ?: ""
                val episodeTag = ep.episodeNumber?.let { "E${it.toString().padStart(2, '0')}" } ?: ""
                val tag = seasonTag + episodeTag
                val titleText = if (tag.isNotBlank()) "$tag • ${ep.displayTitle}" else ep.displayTitle

                androidx.compose.material3.Card(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clickable { onPlayMedia(ep) }
                ) {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.padding(12.dp)
                    ) {
                        androidx.compose.material3.Text(
                            text = titleText,
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}
