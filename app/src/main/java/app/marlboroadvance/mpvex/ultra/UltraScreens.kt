package app.marlboroadvance.mpvex.ultra

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.util.Locale

private val OttBg = Color(0xFF07090D)
private val OttSurface = Color(0xFF11151E)
private val OttAccent = Color(0xFF22D3EE)
private val OttTextMuted = Color(0xFF9CA3AF)

@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    onRefresh: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onOpenDetails: (MediaItem) -> Unit = onPlayMedia
) {
    var query by remember { mutableStateOf("") }

    val filteredMovies = remember(state.movies, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            state.movies
        } else {
            state.movies.filter { movie ->
                movie.displayTitle.lowercase(Locale.ROOT).contains(q) ||
                    movie.tmdb?.title?.lowercase(Locale.ROOT)?.contains(q) == true
            }
        }
    }

    val filteredSeries = remember(state.series, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            state.series
        } else {
            state.series.filter { group ->
                group.title.lowercase(Locale.ROOT).contains(q) ||
                    group.tmdb?.title?.lowercase(Locale.ROOT)?.contains(q) == true
            }
        }
    }

    val heroItem = filteredMovies.firstOrNull { !it.tmdb?.backdropPath.isNullOrBlank() }
        ?: filteredMovies.firstOrNull()
        ?: filteredSeries.firstOrNull()?.episodes?.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OttBg)
    ) {
        if (state.isLoading && state.movies.isEmpty() && state.series.isEmpty()) {
            CircularProgressIndicator(
                color = OttAccent,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                OttTopBar(
                    query = query,
                    onQueryChange = { query = it },
                    onRefresh = onRefresh
                )
            }

            if (state.errorMessage != null) {
                item {
                    Surface(
                        color = Color(0xFF2A1215),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (heroItem != null) {
                item {
                    OttHeroCard(
                        item = heroItem,
                        onPlay = { onPlayMedia(heroItem) },
                        onInfo = { onOpenDetails(heroItem) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            if (filteredMovies.isNotEmpty()) {
                item {
                    OttSectionHeader(
                        title = "Your movies",
                        trailing = "${filteredMovies.size} titles"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredMovies) { movie ->
                            OttPosterCard(
                                title = movie.tmdb?.title ?: movie.displayTitle,
                                subtitle = movie.tmdb?.year?.toString() ?: formatBytes(movie.sizeBytes),
                                imageUrl = tmdbImageUrl(
                                    path = movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath,
                                    size = "w342"
                                ),
                                onClick = { onOpenDetails(movie) }
                            )
                        }
                    }
                }
            }

            if (filteredSeries.isNotEmpty()) {
                item {
                    OttSectionHeader(
                        title = "Series",
                        trailing = "${filteredSeries.size} shows"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredSeries) { group ->
                            OttPosterCard(
                                title = group.tmdb?.title ?: group.title,
                                subtitle = "${group.episodes.size} ep",
                                imageUrl = tmdbImageUrl(
                                    path = group.tmdb?.posterPath ?: group.tmdb?.backdropPath,
                                    size = "w342"
                                ),
                                onClick = { onOpenSeries(group) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OttTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "mpvExUltra",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            FilledIconButton(
                onClick = onRefresh,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = OttSurface,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Search movies or series", color = OttTextMuted) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = OttTextMuted
                )
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = OttSurface,
                unfocusedContainerColor = OttSurface,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = OttAccent.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OttHeroCard(
    item: MediaItem,
    onPlay: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tmdb = item.tmdb
    val backdropUrl = tmdbImageUrl(
        path = tmdb?.backdropPath ?: tmdb?.posterPath,
        size = "w780"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(390.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(OttSurface)
            .clickable(onClick = onInfo)
    ) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = tmdb?.title ?: item.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0x6607090D),
                        1.0f to Color(0xF207090D)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CONTINUE YOUR STORY",
                color = OttAccent,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = tmdb?.title ?: item.displayTitle,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val overview = tmdb?.overview.orEmpty()
            if (overview.isNotBlank()) {
                Text(
                    text = overview,
                    color = Color(0xFFE5E7EB),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OttAccent,
                        contentColor = Color(0xFF061014)
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play", fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = onInfo,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x881F2937))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Details",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun OttPosterCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(204.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(OttSurface)
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = OttTextMuted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1
        )
    }
}

@Composable
private fun OttSectionHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = trailing,
            color = OttTextMuted,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun tmdbImageUrl(path: String?, size: String): String? {
    if (path.isNullOrBlank()) return null
    return if (path.startsWith("http")) path else "https://image.tmdb.org/t/p/$size$path"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.2f GB", gb)
    } else {
        String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
    }
}
