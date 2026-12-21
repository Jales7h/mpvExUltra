package app.marlboroadvance.mpvex.ultra

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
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
                    UltraSeriesEpisodesScreen(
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

        lifecycleScope.launch {
            refreshLibrary(enrichWithTmdb = true)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UltraSeriesEpisodesScreen(
    group: SeriesGroup,
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group.title) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(group.episodes, key = { it.id }) { ep ->
                val seasonTag = ep.seasonNumber?.let { "S${it.toString().padStart(2, '0')}" } ?: ""
                val episodeTag = ep.episodeNumber?.let { "E${it.toString().padStart(2, '0')}" } ?: ""
                val tag = seasonTag + episodeTag
                val titleText = if (tag.isNotBlank()) "$tag • ${ep.displayTitle}" else ep.displayTitle

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayMedia(ep) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}
