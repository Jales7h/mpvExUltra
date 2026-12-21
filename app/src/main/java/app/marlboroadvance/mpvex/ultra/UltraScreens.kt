package app.marlboroadvance.mpvex.ultra

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Locale

private sealed interface FeaturedEntry {
    val title: String
    val overview: String?
    val backdropUrl: String?
    val posterUrl: String?

    data class MovieEntry(val item: MediaItem) : FeaturedEntry {
        override val title = item.tmdb?.title ?: item.displayTitle
        override val overview = item.tmdb?.overview
        override val backdropUrl = resolveArtworkUrl(
            item.tmdb?.backdropPath ?: item.tmdb?.posterPath,
            tmdbSize = "w780"
        )
        override val posterUrl = resolveArtworkUrl(
            item.tmdb?.posterPath ?: item.tmdb?.backdropPath,
            tmdbSize = "w342"
        )
    }

    data class SeriesEntry(val group: SeriesGroup) : FeaturedEntry {
        override val title = group.tmdb?.title ?: group.title
        override val overview = group.tmdb?.overview
        override val backdropUrl = resolveArtworkUrl(
            group.tmdb?.backdropPath ?: group.tmdb?.posterPath,
            tmdbSize = "w780"
        )
        override val posterUrl = resolveArtworkUrl(
            group.tmdb?.posterPath ?: group.tmdb?.backdropPath,
            tmdbSize = "w342"
        )
    }
}

@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    defaultGridColumns: Int = 3
) {
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = navBottom + 116.dp

    var gridColumns by remember(defaultGridColumns) {
        mutableIntStateOf(defaultGridColumns.coerceIn(2, 4))
    }
    var searchQuery by remember { mutableStateOf("") }
    var quickAddedKeys by remember { mutableStateOf(setOf<String>()) }
    var featuredDetailItem by remember { mutableStateOf<MediaItem?>(null) }
    var featuredDetailSeries by remember { mutableStateOf<SeriesGroup?>(null) }

    if (featuredDetailItem != null) {
        UltraMediaDetailScreen(
            item = featuredDetailItem!!,
            onBack = { featuredDetailItem = null },
            onPlay = onPlayMedia
        )
        return
    }

    if (featuredDetailSeries != null) {
        UltraSeriesDetailScreen(
            group = featuredDetailSeries!!,
            onBack = { featuredDetailSeries = null },
            onPlayEpisode = onPlayMedia
        )
        return
    }

    val featuredEntries = remember(state.movies, state.series) {
        buildList<FeaturedEntry> {
            state.movies.take(3).forEach { add(FeaturedEntry.MovieEntry(it)) }
            state.series.take(3).forEach { add(FeaturedEntry.SeriesEntry(it)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onRescan) {
                        Text("Grant / Retry")
                    }
                }
            }

            selectedTab == 2 -> {
                val needle = searchQuery.trim().lowercase(Locale.ROOT)
                val filteredMovies = if (needle.isEmpty()) state.movies else state.movies.filter {
                    (it.tmdb?.title ?: it.displayTitle).lowercase(Locale.ROOT).contains(needle)
                }
                val filteredSeries = if (needle.isEmpty()) state.series else state.series.filter {
                    (it.tmdb?.title ?: it.title).lowercase(Locale.ROOT).contains(needle)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = statusTop + 12.dp,
                        bottom = contentBottomPadding,
                        start = 14.dp,
                        end = 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = { Text("Search movies & shows...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (filteredSeries.isNotEmpty()) {
                        item { SectionHeader("Shows", filteredSeries.size) }
                        items(filteredSeries.chunked(gridColumns)) { rowItems ->
                            SeriesGridRow(
                                items = rowItems,
                                columns = gridColumns,
                                addedKeys = quickAddedKeys,
                                onToggleAdd = { key ->
                                    quickAddedKeys = if (key in quickAddedKeys) quickAddedKeys - key else quickAddedKeys + key
                                },
                                onOpenSeries = onOpenSeries
                            )
                        }
                    }
                    if (filteredMovies.isNotEmpty()) {
                        item { SectionHeader("Movies", filteredMovies.size) }
                        items(filteredMovies.chunked(gridColumns)) { rowItems ->
                            MovieGridRow(
                                items = rowItems,
                                columns = gridColumns,
                                addedKeys = quickAddedKeys,
                                onToggleAdd = { key ->
                                    quickAddedKeys = if (key in quickAddedKeys) quickAddedKeys - key else quickAddedKeys + key
                                },
                                onOpenMovie = { featuredDetailItem = it }
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = contentBottomPadding)
                ) {
                    if (featuredEntries.isNotEmpty()) {
                        item {
                            FeaturedHeroSection(
                                entries = featuredEntries,
                                statusTop = statusTop,
                                onRescan = onRescan,
                                onPlay = { entry ->
                                    when (entry) {
                                        is FeaturedEntry.MovieEntry -> onPlayMedia(entry.item)
                                        is FeaturedEntry.SeriesEntry -> entry.group.episodes.firstOrNull()?.let(onPlayMedia)
                                    }
                                },
                                onInfo = { entry ->
                                    when (entry) {
                                        is FeaturedEntry.MovieEntry -> featuredDetailItem = entry.item
                                        is FeaturedEntry.SeriesEntry -> featuredDetailSeries = entry.group
                                    }
                                }
                            )
                        }
                    }

                    if (state.series.isNotEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                SectionHeader("Shows", state.series.size)
                            }
                        }
                        items(state.series.chunked(gridColumns)) { rowItems ->
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                                SeriesGridRow(
                                    items = rowItems,
                                    columns = gridColumns,
                                    addedKeys = quickAddedKeys,
                                    onToggleAdd = { key ->
                                        quickAddedKeys = if (key in quickAddedKeys) quickAddedKeys - key else quickAddedKeys + key
                                    },
                                    onOpenSeries = onOpenSeries
                                )
                            }
                        }
                    }

                    if (state.movies.isNotEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                SectionHeader("Movies", state.movies.size)
                            }
                        }
                        items(state.movies.chunked(gridColumns)) { rowItems ->
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                                MovieGridRow(
                                    items = rowItems,
                                    columns = gridColumns,
                                    addedKeys = quickAddedKeys,
                                    onToggleAdd = { key ->
                                        quickAddedKeys = if (key in quickAddedKeys) quickAddedKeys - key else quickAddedKeys + key
                                    },
                                    onOpenMovie = { featuredDetailItem = it }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingBottomPill(
            selectedTab = selectedTab,
            onHomeClick = { onSelectTab(0) },
            onSearchClick = { onSelectTab(2) },
            onSettingsClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBottom + 12.dp)
        )
    }
}

@Composable
private fun FeaturedHeroSection(
    entries: List<FeaturedEntry>,
    statusTop: Dp,
    onRescan: () -> Unit,
    onPlay: (FeaturedEntry) -> Unit,
    onInfo: (FeaturedEntry) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { entries.size })

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(500.dp)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val entry = entries[page]
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = entry.backdropUrl ?: entry.posterUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x66000000),
                                0.45f to Color(0x33000000),
                                0.80f to Color(0xE6000000),
                                1.0f to Color.Black
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "FEATURED IN LIBRARY",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = entry.title,
                        color = Color.White,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    entry.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = overview,
                            color = Color(0xFFD1D5DB),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onPlay(entry) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play", fontWeight = FontWeight.SemiBold)
                            }
                            Surface(
                                onClick = { onInfo(entry) },
                                shape = CircleShape,
                                color = Color(0xB322262E),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Info, contentDescription = "Details", tint = Color.White)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(entries.size) { index ->
                                val active = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (active) 20.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color(0x66FFFFFF))
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            onClick = onRescan,
            shape = CircleShape,
            color = Color(0x99111318),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = statusTop + 10.dp, end = 14.dp)
                .size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Refresh, contentDescription = "Rescan", tint = Color.White)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = count.toString(),
            color = Color(0xFF9CA3AF),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun MovieGridRow(
    items: List<MediaItem>,
    columns: Int,
    addedKeys: Set<String>,
    onToggleAdd: (String) -> Unit,
    onOpenMovie: (MediaItem) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val meta = item.tmdb
            val key = "m:${item.uriString}"
            PosterCard(
                title = meta?.title ?: item.displayTitle,
                year = meta?.year,
                rating = meta?.voteAverage,
                artworkUrl = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342"),
                isAdded = key in addedKeys,
                onToggleAdd = { onToggleAdd(key) },
                onClick = { onOpenMovie(item) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat(columns - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SeriesGridRow(
    items: List<SeriesGroup>,
    columns: Int,
    addedKeys: Set<String>,
    onToggleAdd: (String) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { group ->
            val meta = group.tmdb
            val key = "s:${group.key}"
            PosterCard(
                title = meta?.title ?: group.title,
                year = meta?.year ?: "${group.episodes.size} ep",
                rating = meta?.voteAverage,
                artworkUrl = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342"),
                isAdded = key in addedKeys,
                onToggleAdd = { onToggleAdd(key) },
                onClick = { onOpenSeries(group) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat(columns - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PosterCard(
    title: String,
    year: String?,
    rating: Double?,
    artworkUrl: String?,
    isAdded: Boolean,
    onToggleAdd: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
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
                Surface(
                    onClick = onToggleAdd,
                    shape = CircleShape,
                    color = Color(0xA612151C),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (rating != null && rating > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC12151C),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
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
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!year.isNullOrBlank()) {
            Text(
                text = year,
                color = Color(0xFF9CA3AF),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FloatingBottomPill(
    selectedTab: Int,
    onHomeClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xF01C1F26),
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onHomeClick,
                shape = RoundedCornerShape(999.dp),
                color = if (selectedTab != 2) Color.White else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Home",
                        tint = if (selectedTab != 2) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Home",
                        color = if (selectedTab != 2) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            IconButton(onClick = onSearchClick, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
            }
            IconButton(onClick = onSettingsClick, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }
    }
}

@Composable
fun UltraMediaDetailScreen(
    item: MediaItem,
    onBack: () -> Unit,
    onPlay: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val meta = item.tmdb
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var expanded by remember { mutableStateOf(false) }
    var hiddenFlag by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(bottom = navBottom + 124.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
            ) {
                AsyncImage(
                    model = resolveArtworkUrl(meta?.backdropPath ?: meta?.posterPath, tmdbSize = "w780"),
                    contentDescription = item.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x55000000),
                                0.70f to Color(0xAA000000),
                                1.0f to Color.Black
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 10.dp, start = 14.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xB3191C22)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                            Text("Back", color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = Color(0xB3191C22),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "FROM YOUR LIBRARY",
                        color = Color(0xFF9CA3AF),
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = meta?.title ?: item.displayTitle,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOfNotNull(meta?.year, "Movie").joinToString(" • "),
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342"),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(114.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = meta?.title ?: item.displayTitle,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOfNotNull(meta?.year, "Movie").joinToString(" • "),
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val mins = (item.durationMs / 60_000L).takeIf { it > 0L }
                        if (mins != null) {
                            MetaChip("${mins}m")
                        }
                        if (meta?.voteAverage != null && meta.voteAverage > 0.0) {
                            MetaChip("★ ${String.format(Locale.US, "%.1f", meta.voteAverage)}")
                        }
                    }
                }
            }
        }

        meta?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        text = overview,
                        color = Color(0xFFE5E7EB),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (expanded) "Show less" else "Read more",
                        color = Color(0xFF22D3EE),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable { expanded = !expanded }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPlay(item) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF22D3EE),
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play", fontWeight = FontWeight.SemiBold)
                }
                Surface(
                    onClick = { hiddenFlag = !hiddenFlag },
                    shape = CircleShape,
                    color = Color(0xFF1F232C),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = if (hiddenFlag) Color(0xFF22D3EE) else Color.White
                        )
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Ready to play", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetaChip("Movie")
                    MetaChip(item.fileName.substringAfterLast('.').uppercase(Locale.ROOT))
                }
                Spacer(modifier = Modifier.height(22.dp))
                Text("Production", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(item.fileName, color = Color(0xFF9CA3AF), fontSize = 13.sp)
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
    var hiddenFlag by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(bottom = navBottom + 128.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 10.dp, start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342"),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(126.dp)
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF1F232C)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                            Text("Back", color = Color.White)
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = meta?.title ?: group.title,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = Color(0xFF1F232C),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                    Text(
                        text = listOfNotNull(meta?.year, "Series").joinToString(" • "),
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val mins = (group.episodes.firstOrNull()?.durationMs ?: 0L) / 60_000L
                        if (mins > 0L) MetaChip("${mins}m")
                        if (meta?.voteAverage != null && meta.voteAverage > 0.0) {
                            MetaChip("★ ${String.format(Locale.US, "%.1f", meta.voteAverage)}")
                        }
                    }
                }
            }
        }

        meta?.overview?.takeIf { it.isNotBlank() }?.let { overview ->
            item {
                Text(
                    text = overview,
                    color = Color(0xFFE5E7EB),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                group.episodes.firstOrNull()?.let { first ->
                    Button(
                        onClick = { onPlayEpisode(first) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF22D3EE),
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play", fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    onClick = { hiddenFlag = !hiddenFlag },
                    shape = CircleShape,
                    color = Color(0xFF1F232C),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = if (hiddenFlag) Color(0xFF22D3EE) else Color.White
                        )
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Ready to play", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                Spacer(modifier = Modifier.height(10.dp))
                MetaChip("Series")
                Spacer(modifier = Modifier.height(18.dp))
                Text("Seasons", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF151820),
                    modifier = Modifier
                        .width(138.dp)
                        .aspectRatio(0.68f)
                ) {
                    AsyncImage(
                        model = resolveArtworkUrl(meta?.posterPath ?: meta?.backdropPath, tmdbSize = "w342"),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Limited Series", color = Color(0xFF22D3EE), fontSize = 12.sp)
                Text("${group.episodes.size} episodes", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                Spacer(modifier = Modifier.height(18.dp))
                Text("Episodes", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        items(group.episodes.chunked(2)) { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEachIndexed { idx, ep ->
                    val label = "${ep.episodeNumber ?: (idx + 1)}. ${ep.displayTitle}"
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onPlayEpisode(ep) }
                    ) {
                        AsyncImage(
                            model = resolveArtworkUrl(meta?.backdropPath ?: meta?.posterPath, tmdbSize = "w500"),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.65f)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1E222B)
    ) {
        Text(
            text = text,
            color = Color(0xFFE5E7EB),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
