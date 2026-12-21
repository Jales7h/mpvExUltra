package app.marlboroadvance.mpvex.ultra

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

private val AmoledBlack = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0C0C0F)
private val AmoledElevated = Color(0xFF16161B)
private val AmoledBorder = Color(0xFF26262E)
private val AccentCyan = Color(0xFF26C6DA)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextMuted = Color(0xFF9E9EA8)

@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    onRefresh: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenMovieDetail: (MediaItem) -> Unit,
    onOpenSeriesDetail: (SeriesGroup) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var enrichTmdbEnabled by remember { mutableStateOf(true) }

    val heroItems = remember(state.continueWatching, state.movies, state.series) {
        buildList {
            addAll(state.continueWatching.take(5))
            if (isEmpty()) {
                addAll(state.movies.take(4))
                state.series.take(3).forEach { group ->
                    group.episodes.firstOrNull()?.let { ep ->
                        add(ep.copy(displayTitle = group.title, tmdb = group.tmdb ?: ep.tmdb))
                    }
                }
            }
        }
    }

    val filteredMovies = remember(state.movies, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) state.movies else state.movies.filter {
            (it.tmdb?.title ?: it.displayTitle).lowercase(Locale.ROOT).contains(q) ||
                it.fileName.lowercase(Locale.ROOT).contains(q)
        }
    }

    val filteredSeries = remember(state.series, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) state.series else state.series.filter {
            (it.tmdb?.title ?: it.title).lowercase(Locale.ROOT).contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        when (selectedTab) {
            0 -> HomeTabContent(
                state = state,
                heroItems = heroItems,
                onRefresh = onRefresh,
                onPlayMedia = onPlayMedia,
                onOpenMovieDetail = onOpenMovieDetail,
                onOpenSeriesDetail = onOpenSeriesDetail
            )

            1 -> SearchTabContent(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                movies = filteredMovies,
                series = filteredSeries,
                onOpenMovieDetail = onOpenMovieDetail,
                onOpenSeriesDetail = onOpenSeriesDetail
            )

            else -> SettingsTabContent(
                state = state,
                enrichTmdbEnabled = enrichTmdbEnabled,
                onToggleEnrich = { enrichTmdbEnabled = it },
                onRefresh = onRefresh
            )
        }

        FloatingBottomNavBar(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
private fun HomeTabContent(
    state: UltraLibraryState,
    heroItems: List<MediaItem>,
    onRefresh: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenMovieDetail: (MediaItem) -> Unit,
    onOpenSeriesDetail: (SeriesGroup) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        if (heroItems.isNotEmpty()) {
            item {
                DynamicHeroPager(
                    items = heroItems,
                    onPlayMedia = onPlayMedia,
                    onOpenDetail = { item ->
                        if (item.kind == MediaKind.SERIES_EPISODE && !item.seriesKey.isNullOrBlank()) {
                            val group = state.series.firstOrNull { it.key == item.seriesKey }
                            if (group != null) onOpenSeriesDetail(group) else onOpenMovieDetail(item)
                        } else {
                            onOpenMovieDetail(item)
                        }
                    },
                    onRefresh = onRefresh
                )
            }
        }

        if (state.continueWatching.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Continue watching",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.continueWatching.size} in progress",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.continueWatching, key = { it.id }) { item ->
                        ContinueWatchingCard(
                            item = item,
                            onClick = { onOpenMovieDetail(item) }
                        )
                    }
                }
            }
        }

        if (state.series.isNotEmpty()) {
            item {
                RailHeader(title = "Shows", count = state.series.size)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.series, key = { it.key }) { group ->
                        val poster = group.tmdb?.posterPath
                            ?: group.episodes.firstNotNullOfOrNull { it.tmdb?.posterPath }
                            ?: group.tmdb?.backdropPath
                        val title = group.tmdb?.title ?: group.title
                        PosterCard(
                            title = title,
                            posterUrl = poster,
                            progressFraction = 0f,
                            onClick = { onOpenSeriesDetail(group) }
                        )
                    }
                }
            }
        }

        if (state.movies.isNotEmpty()) {
            item {
                RailHeader(title = "Movies", count = state.movies.size)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.movies, key = { it.id }) { movie ->
                        val poster = movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath
                        val title = movie.tmdb?.title ?: movie.displayTitle
                        PosterCard(
                            title = title,
                            posterUrl = poster,
                            progressFraction = movie.progress?.progressFraction ?: 0f,
                            onClick = { onOpenMovieDetail(movie) }
                        )
                    }
                }
            }
        }

        if (state.isLoading && heroItems.isEmpty() && state.movies.isEmpty() && state.series.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentCyan)
                }
            }
        } else if (!state.isLoading && heroItems.isEmpty() && state.movies.isEmpty() && state.series.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.errorMessage ?: "No local media found",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentCyan,
                            contentColor = AmoledBlack
                        )
                    ) {
                        Text("Rescan library")
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicHeroPager(
    items: List<MediaItem>,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onRefresh: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            val imageUrl = item.tmdb?.backdropPath ?: item.tmdb?.posterPath
            val title = item.tmdb?.title ?: item.displayTitle
            val isContinue = item.progress?.isInProgress == true

            Box(modifier = Modifier.fillMaxSize()) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AmoledElevated)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    AmoledBlack.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    AmoledBlack.copy(alpha = 0.85f),
                                    AmoledBlack
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isContinue) "CONTINUE YOUR STORY" else "FEATURED IN LIBRARY",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    item.tmdb?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary.copy(alpha = 0.82f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Surface(
                            onClick = { onPlayMedia(item) },
                            shape = CircleShape,
                            color = AccentCyan,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = AmoledBlack,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = { onOpenDetail(item) },
                            shape = CircleShape,
                            color = AmoledElevated.copy(alpha = 0.9f),
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, AmoledBorder, CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = "Details",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(AmoledBlack.copy(alpha = 0.65f))
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Refresh library",
                tint = TextPrimary
            )
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(items.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 18.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) AccentCyan else TextMuted.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: MediaItem,
    onClick: () -> Unit
) {
    val imageUrl = item.tmdb?.backdropPath ?: item.tmdb?.posterPath
    val title = item.tmdb?.title ?: item.displayTitle
    val fraction = item.progress?.progressFraction ?: 0f

    Column(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(AmoledElevated)
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                color = AccentCyan,
                trackColor = AmoledBlack.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(4.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PosterCard(
    title: String,
    posterUrl: String?,
    progressFraction: Float,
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
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(AmoledElevated)
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
        ) {
            if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(10.dp)
                )
            }
            if (progressFraction > 0f) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = AccentCyan,
                    trackColor = AmoledBlack.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RailHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}

@Composable
private fun SearchTabContent(
    query: String,
    onQueryChange: (String) -> Unit,
    movies: List<MediaItem>,
    series: List<SeriesGroup>,
    onOpenMovieDetail: (MediaItem) -> Unit,
    onOpenSeriesDetail: (SeriesGroup) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search movies & shows") }
            )
        }

        if (series.isNotEmpty()) {
            item { Text("Shows", style = MaterialTheme.typography.titleMedium, color = AccentCyan) }
            items(series, key = { "s_${it.key}" }) { group ->
                Surface(
                    onClick = { onOpenSeriesDetail(group) },
                    shape = RoundedCornerShape(14.dp),
                    color = AmoledSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledElevated)
                        ) {
                            val url = group.tmdb?.posterPath ?: group.tmdb?.backdropPath
                            if (!url.isNullOrBlank()) {
                                AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Column {
                            Text(group.tmdb?.title ?: group.title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("${group.episodeCount} episodes", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (movies.isNotEmpty()) {
            item { Text("Movies", style = MaterialTheme.typography.titleMedium, color = AccentCyan) }
            items(movies, key = { "m_${it.id}" }) { movie ->
                Surface(
                    onClick = { onOpenMovieDetail(movie) },
                    shape = RoundedCornerShape(14.dp),
                    color = AmoledSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledElevated)
                        ) {
                            val url = movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath
                            if (!url.isNullOrBlank()) {
                                AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Column {
                            Text(movie.tmdb?.title ?: movie.displayTitle, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(movie.fileName, color = TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    state: UltraLibraryState,
    enrichTmdbEnabled: Boolean,
    onToggleEnrich: (Boolean) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Ultra Settings", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = AmoledSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Movies indexed: ${state.movies.size}", color = TextPrimary)
                Text("Series groups: ${state.series.size}", color = TextPrimary)
                Text("In progress: ${state.continueWatching.size}", color = TextMuted)
                Text(
                    text = "TMDB enrichment: ${if (enrichTmdbEnabled) "Enabled" else "Off"}",
                    color = AccentCyan,
                    modifier = Modifier.clickable { onToggleEnrich(!enrichTmdbEnabled) }
                )
            }
        }
        Button(
            onClick = onRefresh,
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = AmoledBlack)
        ) {
            Text("Rescan & sync library")
        }
    }
}

@Composable
private fun FloatingBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = AmoledElevated.copy(alpha = 0.96f),
        modifier = modifier.border(1.dp, AmoledBorder, RoundedCornerShape(32.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavPill(
                label = "Home",
                selected = selectedTab == 0,
                icon = { Icon(Icons.Filled.Home, contentDescription = "Home", tint = if (selectedTab == 0) TextPrimary else TextMuted) },
                onClick = { onSelectTab(0) }
            )
            IconButton(onClick = { onSelectTab(1) }) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = if (selectedTab == 1) AccentCyan else TextMuted)
            }
            IconButton(onClick = { onSelectTab(2) }) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = if (selectedTab == 2) AccentCyan else TextMuted)
            }
        }
    }
}

@Composable
private fun NavPill(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) AmoledSurface else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            if (selected) {
                Text(label, color = TextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
