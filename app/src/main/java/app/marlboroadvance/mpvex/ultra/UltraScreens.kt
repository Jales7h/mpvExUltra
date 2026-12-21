package app.marlboroadvance.mpvex.ultra

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Locale

@Composable
fun ultraBottomNavPadding(extraDp: Int = 104): PaddingValues {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(bottom = navBottom + extraDp.dp)
}

@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    defaultGridColumns: Int = 3
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Movies, 1 = Series, 2 = Search
    var searchQuery by remember { mutableStateOf("") }
    var gridColumns by remember(defaultGridColumns) {
        mutableStateOf(defaultGridColumns.coerceIn(2, 4))
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Library",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = {
                            gridColumns = if (gridColumns == 3) 2 else 3
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF1A1D24)
                    ) {
                        Text(
                            text = "${gridColumns} cols",
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "Movies (${state.movies.size})",
                    1 to "Series (${state.series.size})",
                    2 to "Search"
                ).forEach { (index, label) ->
                    val active = selectedTab == index
                    Surface(
                        onClick = { selectedTab = index },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) Color(0xFF22D3EE) else Color(0xFF161920)
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color(0xFF061014) else Color(0xFFCBD5E1),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF22D3EE))
                    }
                }

                state.errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = Color(0xFFF87171),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onRescan) {
                            Text("Retry Scan")
                        }
                    }
                }

                selectedTab == 0 -> {
                    UltraMovieGrid(
                        movies = state.movies,
                        columns = gridColumns,
                        bottomPadding = navBottom + 116.dp,
                        onMovieClick = onPlayMedia
                    )
                }

                selectedTab == 1 -> {
                    UltraSeriesGrid(
                        series = state.series,
                        columns = gridColumns,
                        bottomPadding = navBottom + 116.dp,
                        onSeriesClick = onOpenSeries
                    )
                }

                else -> {
                    val needle = searchQuery.trim().lowercase(Locale.ROOT)
                    val matchedMovies = if (needle.isEmpty()) {
                        state.movies
                    } else {
                        state.movies.filter {
                            (it.tmdb?.title ?: it.displayTitle).lowercase(Locale.ROOT).contains(needle)
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = { Text("Search movies...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                        UltraMovieGrid(
                            movies = matchedMovies,
                            columns = gridColumns,
                            bottomPadding = navBottom + 116.dp,
                            onMovieClick = onPlayMedia
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xE6181B22),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBottom + 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { selectedTab = 0 },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selectedTab != 2) Color.White else Color.Transparent
                ) {
                    Text(
                        text = "Home",
                        color = if (selectedTab != 2) Color(0xFF0A0B0E) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun UltraMovieGrid(
    movies: List<MediaItem>,
    onMovieClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    bottomPadding: Dp = 116.dp
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceIn(2, 4)),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(movies, key = { it.uriString }) { item ->
            val meta = item.tmdb
            val poster = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342")
            PosterGridCard(
                title = meta?.title ?: item.displayTitle,
                subtitle = meta?.year,
                rating = meta?.voteAverage,
                artworkUrl = poster,
                onClick = { onMovieClick(item) }
            )
        }
    }
}

@Composable
fun UltraSeriesGrid(
    series: List<SeriesGroup>,
    onSeriesClick: (SeriesGroup) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    bottomPadding: Dp = 116.dp
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceIn(2, 4)),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(series, key = { it.key }) { group ->
            val meta = group.tmdb
            val poster = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342")
            PosterGridCard(
                title = meta?.title ?: group.title,
                subtitle = meta?.year ?: "${group.episodes.size} ep",
                rating = meta?.voteAverage,
                artworkUrl = poster,
                onClick = { onSeriesClick(group) }
            )
        }
    }
}

@Composable
private fun PosterGridCard(
    title: String,
    subtitle: String?,
    rating: Double?,
    artworkUrl: String?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF151820),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xE6090B0F))
                        )
                    )
            )

            if (rating != null && rating > 0.0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC10131A),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = "★ ${String.format(Locale.US, "%.1f", rating)}",
                        color = Color(0xFFFFC857),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = Color(0xFFCBD5E1),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun UltraSeriesDetailScreen(
    group: SeriesGroup,
    onBack: () -> Unit,
    onPlayEpisode: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val meta = group.tmdb
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var expandedOverview by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E)),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = statusTop + 10.dp,
            bottom = navBottom + 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0xFF1A1D26),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }
                Text(
                    text = meta?.title ?: group.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val poster = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342")
                AsyncImage(
                    model = poster,
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 104.dp, height = 152.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF161922))
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = listOfNotNull(
                            meta?.year,
                            "Series",
                            meta?.voteAverage?.takeIf { it > 0.0 }?.let { "★ ${String.format(Locale.US, "%.1f", it)}" }
                        ).joinToString(" • "),
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                    group.episodes.firstOrNull()?.let { firstEp ->
                        Button(
                            onClick = { onPlayEpisode(firstEp) },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Play")
                        }
                    }
                }
            }
        }

        meta?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = overview,
                        color = Color(0xFFE2E8F0),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = if (expandedOverview) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        onClick = { expandedOverview = !expandedOverview },
                        color = Color.Transparent
                    ) {
                        Text(
                            text = if (expandedOverview) "Show less" else "Read more",
                            color = Color(0xFF38BDF8),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Episodes",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(group.episodes, key = { it.uriString }) { episode ->
            val thumb = resolveArtworkUrl(
                meta?.backdropPath ?: meta?.posterPath,
                tmdbSize = "w500"
            )
            Surface(
                onClick = { onPlayEpisode(episode) },
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF151821),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = episode.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 116.dp, height = 68.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E1117))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val epLabel = episode.episodeNumber?.let { "Episode $it" } ?: episode.displayTitle
                        Text(
                            text = epLabel,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = episode.fileName,
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
