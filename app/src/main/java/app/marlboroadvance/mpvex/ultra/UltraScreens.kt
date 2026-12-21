package app.marlboroadvance.mpvex.ultra

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Locale

private val AmoledBlack = Color(0xFF000000)
private val GlassSurface = Color(0xFF141418).copy(alpha = 0.78f)
private val GlassElevated = Color(0xFF1C1C22).copy(alpha = 0.90f)
private val BadgeGlass = Color(0xFF18181D).copy(alpha = 0.76f)
private val GlassSheenBorder = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.24f),
        Color.White.copy(alpha = 0.06f)
    )
)
private val GlassPillBorder = Brush.horizontalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.26f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.22f)
    )
)
private val PureWhite = Color(0xFFFFFFFF)
private val StarGold = Color(0xFFFFC107)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFF2F2F7)
private val TextMuted = Color(0xFFB4B4C0)
private const val GRID_COLUMNS = 2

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
        val allSeriesEpisodes = state.series.flatMap { group ->
            group.episodes.map { ep ->
                ep.copy(
                    displayTitle = group.tmdb?.title ?: group.title,
                    tmdb = group.tmdb ?: ep.tmdb
                )
            }
        }
        val allMedia = state.movies + allSeriesEpisodes

        val inProgress = allMedia
            .filter { it.progress?.isInProgress == true }
            .sortedByDescending { it.progress?.lastPlayedEpochMs ?: 0L }

        val watched = allMedia
            .filter { it.progress?.completed == true }
            .sortedByDescending { it.progress?.lastPlayedEpochMs ?: 0L }

        val prioritized = (inProgress + watched)
            .distinctBy { it.uriString }
            .take(5)

        if (prioritized.isNotEmpty()) {
            prioritized
        } else {
            buildList {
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

        FloatingGlassNavBar(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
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
    val seriesRows = remember(state.series) { state.series.chunked(GRID_COLUMNS) }
    val movieRows = remember(state.movies) { state.movies.chunked(GRID_COLUMNS) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        if (heroItems.isNotEmpty()) {
            item {
                CrispHeroPager(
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
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Continue watching",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = "${state.continueWatching.size} in progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.continueWatching, key = { it.id }) { item ->
                        ContinueWatchingGlassCard(
                            item = item,
                            onClick = { onOpenMovieDetail(item) }
                        )
                    }
                }
            }
        }

        if (state.series.isNotEmpty()) {
            item { SectionHeading(title = "Shows", count = state.series.size) }
            items(
                items = seriesRows,
                key = { row -> "srow_${row.joinToString("_") { it.key }}" }
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (group in row) {
                        val poster = group.tmdb?.posterPath
                            ?: group.episodes.firstNotNullOfOrNull { it.tmdb?.posterPath }
                            ?: group.tmdb?.backdropPath
                        val groupProgress = group.episodes
                            .mapNotNull { it.progress?.progressFraction }
                            .maxOrNull() ?: 0f
                        OverlayPosterCard(
                            title = group.tmdb?.title ?: group.title,
                            year = group.tmdb?.year,
                            rating = group.tmdb?.voteAverage,
                            posterUrl = poster,
                            progressFraction = groupProgress,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenSeriesDetail(group) },
                            onActionClick = { onOpenSeriesDetail(group) }
                        )
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (state.movies.isNotEmpty()) {
            item { SectionHeading(title = "Movies", count = state.movies.size) }
            items(
                items = movieRows,
                key = { row -> "mrow_${row.joinToString("_") { it.id }}" }
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (movie in row) {
                        val poster = movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath
                        OverlayPosterCard(
                            title = movie.tmdb?.title ?: movie.displayTitle,
                            year = movie.tmdb?.year,
                            rating = movie.tmdb?.voteAverage,
                            posterUrl = poster,
                            progressFraction = movie.progress?.progressFraction ?: 0f,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenMovieDetail(movie) },
                            onActionClick = { onOpenMovieDetail(movie) }
                        )
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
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
                    CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
                }
            }
        } else if (!state.isLoading && heroItems.isEmpty() && state.movies.isEmpty() && state.series.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = state.errorMessage ?: "No local media found",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = AmoledBlack
                        )
                    ) {
                        Text("Rescan library", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayPosterCard(
    title: String,
    year: String?,
    rating: Double?,
    posterUrl: String?,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onActionClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(20.dp))
            .background(GlassSurface)
            .border(1.dp, GlassSheenBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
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
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(14.dp)
            )
        }

        // Bottom scrim so title & year stay crisp over light or bright posters
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        0.78f to AmoledBlack.copy(alpha = 0.72f),
                        1.0f to AmoledBlack.copy(alpha = 0.94f)
                    )
                )
        )

        // Top row: '+' action pill + rating pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onActionClick != null) {
                Surface(
                    onClick = onActionClick,
                    shape = CircleShape,
                    color = BadgeGlass,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Details",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(34.dp))
            }

            if (rating != null && rating > 0.0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BadgeGlass
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = StarGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", rating),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Bottom overlay: Title + Year + optional thin progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = year?.takeIf { it.isNotBlank() } ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary.copy(alpha = 0.85f),
                maxLines = 1
            )
            if (progressFraction > 0f) {
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0f, 1f) },
                    color = PureWhite,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun CrispHeroPager(
    items: List<MediaItem>,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onRefresh: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(items.size, isDragged) {
        if (items.size <= 1 || isDragged) return@LaunchedEffect
        while (true) {
            delay(5500L)
            val nextPage = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(nextPage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            val imageUrl = item.tmdb?.backdropPath ?: item.tmdb?.posterPath
            val title = item.tmdb?.title ?: item.displayTitle
            val isContinue = item.progress?.isInProgress == true
            val isWatched = item.progress?.completed == true
            val eyebrowText = when {
                isContinue -> "CONTINUE YOUR STORY"
                isWatched -> "RECENTLY WATCHED"
                else -> "FEATURED IN LIBRARY"
            }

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
                            .background(GlassElevated)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to AmoledBlack.copy(alpha = 0.48f),
                                0.25f to Color.Transparent,
                                0.62f to AmoledBlack.copy(alpha = 0.65f),
                                0.88f to AmoledBlack.copy(alpha = 0.96f),
                                1.0f to AmoledBlack
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = eyebrowText,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    item.tmdb?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Button(
                            onClick = { onPlayMedia(item) },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PureWhite,
                                contentColor = AmoledBlack
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isContinue) "Resume" else "Play",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            onClick = { onOpenDetail(item) },
                            shape = CircleShape,
                            color = GlassSurface,
                            modifier = Modifier
                                .size(46.dp)
                                .border(1.dp, GlassSheenBorder, CircleShape)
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
                .padding(14.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(GlassSurface)
                .border(1.dp, GlassSheenBorder, CircleShape)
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
                    .padding(end = 20.dp, bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(items.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (active) 20.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (active) PureWhite else TextMuted.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingGlassCard(
    item: MediaItem,
    onClick: () -> Unit
) {
    val imageUrl = item.tmdb?.backdropPath ?: item.tmdb?.posterPath
    val title = item.tmdb?.title ?: item.displayTitle
    val fraction = item.progress?.progressFraction ?: 0f

    Column(
        modifier = Modifier
            .width(214.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(GlassElevated)
                .border(1.dp, GlassSheenBorder, RoundedCornerShape(18.dp))
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (fraction > 0f) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                color = PureWhite,
                trackColor = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeading(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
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
    val seriesRows = remember(series) { series.chunked(GRID_COLUMNS) }
    val movieRows = remember(movies) { movies.chunked(GRID_COLUMNS) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search movies & shows", color = TextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PureWhite.copy(alpha = 0.65f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
                    focusedContainerColor = GlassSurface,
                    unfocusedContainerColor = GlassSurface,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        if (series.isNotEmpty()) {
            item {
                Text(
                    text = "SHOWS",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
            }
            items(
                items = seriesRows,
                key = { row -> "ssrow_${row.joinToString("_") { it.key }}" }
            ) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (group in row) {
                        val poster = group.tmdb?.posterPath
                            ?: group.episodes.firstNotNullOfOrNull { it.tmdb?.posterPath }
                            ?: group.tmdb?.backdropPath
                        val groupProgress = group.episodes
                            .mapNotNull { it.progress?.progressFraction }
                            .maxOrNull() ?: 0f
                        OverlayPosterCard(
                            title = group.tmdb?.title ?: group.title,
                            year = group.tmdb?.year,
                            rating = group.tmdb?.voteAverage,
                            posterUrl = poster,
                            progressFraction = groupProgress,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenSeriesDetail(group) },
                            onActionClick = { onOpenSeriesDetail(group) }
                        )
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (movies.isNotEmpty()) {
            item {
                Text(
                    text = "MOVIES",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
            }
            items(
                items = movieRows,
                key = { row -> "smrow_${row.joinToString("_") { it.id }}" }
            ) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (movie in row) {
                        val poster = movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath
                        OverlayPosterCard(
                            title = movie.tmdb?.title ?: movie.displayTitle,
                            year = movie.tmdb?.year,
                            rating = movie.tmdb?.voteAverage,
                            posterUrl = poster,
                            progressFraction = movie.progress?.progressFraction ?: 0f,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenMovieDetail(movie) },
                            onActionClick = { onOpenMovieDetail(movie) }
                        )
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Ultra Settings",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GlassSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassSheenBorder, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Movies indexed: ${state.movies.size}", color = TextPrimary)
                Text("Series groups: ${state.series.size}", color = TextPrimary)
                Text("In progress: ${state.continueWatching.size}", color = TextSecondary)
                Text(
                    text = "TMDB enrichment: ${if (enrichTmdbEnabled) "Enabled" else "Off"}",
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onToggleEnrich(!enrichTmdbEnabled) }
                )
            }
        }
        Button(
            onClick = onRefresh,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = AmoledBlack)
        ) {
            Text("Rescan & sync library", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FloatingGlassNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(34.dp),
        color = GlassElevated,
        modifier = modifier.border(1.dp, GlassPillBorder, RoundedCornerShape(34.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassNavPill(
                label = "Home",
                selected = selectedTab == 0,
                icon = {
                    Icon(
                        Icons.Filled.Home,
                        contentDescription = "Home",
                        tint = if (selectedTab == 0) AmoledBlack else TextSecondary
                    )
                },
                onClick = { onSelectTab(0) }
            )
            IconButton(onClick = { onSelectTab(1) }) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = if (selectedTab == 1) PureWhite else TextSecondary
                )
            }
            IconButton(onClick = { onSelectTab(2) }) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = if (selectedTab == 2) PureWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun GlassNavPill(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = if (selected) PureWhite else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            if (selected) {
                Text(
                    text = label,
                    color = AmoledBlack,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
