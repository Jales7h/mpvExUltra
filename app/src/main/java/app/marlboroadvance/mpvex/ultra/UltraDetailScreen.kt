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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.util.Locale

private val AmoledBlack = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0C0C0F)
private val AmoledElevated = Color(0xFF16161B)
private val AmoledBorder = Color(0xFF26262E)
private val AccentCyan = Color(0xFF26C6DA)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextMuted = Color(0xFF9E9EA8)

sealed interface UltraDetailTarget {
    data class Movie(val item: MediaItem) : UltraDetailTarget
    data class Series(val group: SeriesGroup) : UltraDetailTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltraDetailScreen(
    target: UltraDetailTarget,
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onResetProgress: (uriString: String) -> Unit,
    onApplyManualOverride: (overrideKey: String, meta: TmdbMeta) -> Unit,
    onClearManualOverride: (overrideKey: String) -> Unit,
    onOpenInFileExplorer: (MediaItem) -> Unit
) {
    val scope = rememberCoroutineScope()

    val kind = when (target) {
        is UltraDetailTarget.Movie -> MediaKind.MOVIE
        is UltraDetailTarget.Series -> MediaKind.SERIES_EPISODE
    }
    val tmdbMeta = when (target) {
        is UltraDetailTarget.Movie -> target.item.tmdb
        is UltraDetailTarget.Series -> target.group.tmdb
    }
    val overrideKey = when (target) {
        is UltraDetailTarget.Movie -> UltraLibraryScanner.overrideKeyForMovie(target.item)
        is UltraDetailTarget.Series -> UltraLibraryScanner.overrideKeyForSeries(target.group.key)
    }

    val initialTitle = when (target) {
        is UltraDetailTarget.Movie -> target.item.tmdb?.title ?: target.item.displayTitle
        is UltraDetailTarget.Series -> target.group.tmdb?.title ?: target.group.title
    }

    val episodes = when (target) {
        is UltraDetailTarget.Movie -> emptyList()
        is UltraDetailTarget.Series -> target.group.episodes
    }

    var selectedEpisode by remember(target) {
        mutableStateOf(
            when (target) {
                is UltraDetailTarget.Movie -> target.item
                is UltraDetailTarget.Series -> target.group.episodes.firstOrNull { it.progress?.isInProgress == true }
                    ?: target.group.episodes.firstOrNull()
            }
        )
    }

    var details by remember(tmdbMeta?.id, kind) { mutableStateOf<TmdbDetails?>(null) }
    var isLoadingDetails by remember(tmdbMeta?.id, kind) { mutableStateOf(false) }
    var seasonEpisodes by remember(tmdbMeta?.id, selectedEpisode?.seasonNumber) {
        mutableStateOf<List<TmdbEpisodeMeta>>(emptyList())
    }
    var selectedSeasonNumber by remember(target) {
        mutableIntStateOf(
            when (target) {
                is UltraDetailTarget.Movie -> 0
                is UltraDetailTarget.Series -> selectedEpisode?.seasonNumber
                    ?: target.group.episodes.firstNotNullOfOrNull { it.seasonNumber }
                    ?: 1
            }
        )
    }

    var summaryExpanded by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showMoreInfoDialog by remember { mutableStateOf(false) }
    var showSelectDataSheet by remember { mutableStateOf(false) }

    LaunchedEffect(tmdbMeta?.id, kind) {
        val id = tmdbMeta?.id
        if (id != null && id > 0) {
            isLoadingDetails = true
            details = TmdbClient.fetchDetails(tmdbId = id, kind = kind)
            isLoadingDetails = false
        } else {
            details = null
        }
    }

    LaunchedEffect(tmdbMeta?.id, kind, selectedSeasonNumber) {
        val id = tmdbMeta?.id
        if (kind == MediaKind.SERIES_EPISODE && id != null && id > 0 && selectedSeasonNumber >= 0) {
            seasonEpisodes = TmdbClient.fetchSeasonEpisodes(tvId = id, seasonNumber = selectedSeasonNumber)
        } else {
            seasonEpisodes = emptyList()
        }
    }

    val activePlayItem = when (target) {
        is UltraDetailTarget.Movie -> target.item
        is UltraDetailTarget.Series -> selectedEpisode ?: target.group.episodes.firstOrNull()
    }

    val activeEpisodeMeta = remember(seasonEpisodes, activePlayItem) {
        val epNum = activePlayItem?.episodeNumber ?: return@remember null
        val sNum = activePlayItem.seasonNumber ?: selectedSeasonNumber
        seasonEpisodes.firstOrNull { it.seasonNumber == sNum && it.episodeNumber == epNum }
    }

    val backdropUrl = activeEpisodeMeta?.stillPath
        ?: tmdbMeta?.backdropPath
        ?: tmdbMeta?.posterPath

    val isWatched = activePlayItem?.progress?.completed == true

    val summaryText = activeEpisodeMeta?.overview?.takeIf { it.isNotBlank() }
        ?: tmdbMeta?.overview?.takeIf { it.isNotBlank() }
        ?: "No summary available for this title."

    val ratingValue = activeEpisodeMeta?.voteAverage
        ?: details?.voteAverage
        ?: tmdbMeta?.voteAverage

    val runtimeMinutes = activeEpisodeMeta?.runtimeMinutes
        ?: details?.runtimeMinutes
        ?: activePlayItem?.durationMs?.takeIf { it > 0L }?.let { (it / 60_000L).toInt() }

    val dateLabel = activeEpisodeMeta?.airDate
        ?: details?.releaseDate
        ?: tmdbMeta?.year

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                ) {
                    if (!backdropUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = initialTitle,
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
                                        AmoledBlack.copy(alpha = 0.55f),
                                        Color.Transparent,
                                        AmoledBlack.copy(alpha = 0.78f),
                                        AmoledBlack
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        if (target is UltraDetailTarget.Series && activePlayItem != null) {
                            val sNum = activePlayItem.seasonNumber ?: selectedSeasonNumber
                            val eNum = activePlayItem.episodeNumber
                            val badge = if (eNum != null) "SEASON $sNum  EPISODE $eNum" else "SEASON $sNum"
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = activeEpisodeMeta?.name?.takeIf { target is UltraDetailTarget.Series } ?: initialTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val resumeMs = activePlayItem?.progress?.takeIf { it.isInProgress }?.positionMs ?: 0L
                    val playLabel = if (resumeMs > 0L) {
                        "Resume (${formatDurationShort(resumeMs)})"
                    } else {
                        "Play"
                    }

                    Button(
                        onClick = { activePlayItem?.let(onPlayMedia) },
                        enabled = activePlayItem != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(25.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentCyan,
                            contentColor = AmoledBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = playLabel, fontWeight = FontWeight.SemiBold)
                    }

                    Surface(
                        onClick = {
                            activePlayItem?.let { item ->
                                onToggleWatched(item.uriString, !isWatched)
                            }
                        },
                        enabled = activePlayItem != null,
                        shape = CircleShape,
                        color = if (isWatched) AccentCyan.copy(alpha = 0.22f) else AmoledElevated,
                        modifier = Modifier
                            .size(50.dp)
                            .border(1.dp, AmoledBorder, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isWatched) Icons.Filled.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = if (isWatched) "Watched" else "Mark watched",
                                tint = if (isWatched) AccentCyan else TextPrimary
                            )
                        }
                    }
                }
            }

            val genres = details?.genres.orEmpty()
            if (genres.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        items(genres) { genre ->
                            FilterChip(
                                selected = false,
                                onClick = {},
                                label = { Text(genre, color = TextPrimary) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AmoledSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = AmoledBorder
                                )
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = AmoledSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Summary",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!dateLabel.isNullOrBlank()) MetaPill(dateLabel)
                            if (runtimeMinutes != null && runtimeMinutes > 0) MetaPill("${runtimeMinutes}min")
                            if (ratingValue != null) {
                                MetaPill(String.format(Locale.US, "★ %.2f/10", ratingValue))
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary.copy(alpha = 0.88f),
                            maxLines = if (summaryExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .align(Alignment.End)
                                .clickable { summaryExpanded = !summaryExpanded }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (summaryExpanded) "Show less" else "Read more",
                                style = MaterialTheme.typography.labelLarge,
                                color = AccentCyan
                            )
                        }
                    }
                }
            }

            if (target is UltraDetailTarget.Series) {
                val seasons = details?.seasons.orEmpty()
                if (seasons.isNotEmpty()) {
                    item {
                        SectionTitle("Seasons")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(seasons, key = { it.seasonNumber }) { season ->
                                val isSelected = season.seasonNumber == selectedSeasonNumber
                                Column(
                                    modifier = Modifier
                                        .width(118.dp)
                                        .clickable { selectedSeasonNumber = season.seasonNumber }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AmoledElevated)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) AccentCyan else AmoledBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        if (!season.posterPath.isNullOrBlank()) {
                                            AsyncImage(
                                                model = season.posterPath,
                                                contentDescription = season.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = season.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) AccentCyan else TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${season.episodeCount} episodes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                if (episodes.isNotEmpty()) {
                    item {
                        SectionTitle("Episodes")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(episodes, key = { it.id }) { ep ->
                                val epMeta = seasonEpisodes.firstOrNull {
                                    it.episodeNumber == ep.episodeNumber &&
                                        (ep.seasonNumber == null || it.seasonNumber == ep.seasonNumber)
                                }
                                val stillUrl = epMeta?.stillPath ?: tmdbMeta?.backdropPath ?: tmdbMeta?.posterPath
                                val isCurrent = ep.id == activePlayItem?.id
                                val epLabel = ep.episodeNumber?.let { "$it. " } ?: ""
                                val epTitle = epMeta?.name ?: ep.displayTitle

                                Column(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .clickable {
                                            selectedEpisode = ep
                                            onPlayMedia(ep)
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AmoledElevated)
                                            .border(
                                                width = if (isCurrent) 2.dp else 1.dp,
                                                color = if (isCurrent) AccentCyan else AmoledBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        if (!stillUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = stillUrl,
                                                contentDescription = epTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "$epLabel$epTitle",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isCurrent) AccentCyan else TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val cast = details?.cast.orEmpty()
            if (cast.isNotEmpty()) {
                item {
                    SectionTitle("Production")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(cast, key = { it.id }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(104.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .background(AmoledElevated)
                                        .border(1.dp, AmoledBorder, CircleShape)
                                ) {
                                    if (!member.profilePath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = member.profilePath,
                                            contentDescription = member.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (member.character.isNotBlank()) {
                                    Text(
                                        text = member.character,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoadingDetails) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AccentCyan)
                    }
                }
            }
        }

        // Top Bar: Back + Three Dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(AmoledBlack.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(AmoledBlack.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options",
                        tint = TextPrimary
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = AmoledElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("More information", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            showMoreInfoDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset progress", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            activePlayItem?.let { onResetProgress(it.uriString) }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Select data", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            showSelectDataSheet = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open in file explorer", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            activePlayItem?.let(onOpenInFileExplorer)
                        }
                    )
                }
            }
        }
    }

    if (showMoreInfoDialog) {
        AlertDialog(
            onDismissRequest = { showMoreInfoDialog = false },
            containerColor = AmoledElevated,
            title = { Text("More information", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: $initialTitle", color = TextPrimary)
                    activePlayItem?.let { item ->
                        Text("File: ${item.fileName}", color = TextMuted)
                        Text("Size: ${formatBytes(item.sizeBytes)}", color = TextMuted)
                        Text("URI: ${item.uriString}", color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    tmdbMeta?.let { meta ->
                        Text("TMDB ID: ${meta.id}${if (meta.isManualOverride) " (Manual)" else ""}", color = AccentCyan)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreInfoDialog = false }) {
                    Text("Close", color = AccentCyan)
                }
            }
        )
    }

    if (showSelectDataSheet) {
        SelectTmdbDataSheet(
            initialQuery = initialTitle,
            kind = kind,
            hasManualOverride = tmdbMeta?.isManualOverride == true,
            onDismiss = { showSelectDataSheet = false },
            onSelectCandidate = { candidate ->
                onApplyManualOverride(overrideKey, candidate.copy(isManualOverride = true))
                showSelectDataSheet = false
                scope.launch {
                    isLoadingDetails = true
                    details = TmdbClient.fetchDetails(tmdbId = candidate.id, kind = kind)
                    isLoadingDetails = false
                }
            },
            onClearOverride = {
                onClearManualOverride(overrideKey)
                showSelectDataSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectTmdbDataSheet(
    initialQuery: String,
    kind: MediaKind,
    hasManualOverride: Boolean,
    onDismiss: () -> Unit,
    onSelectCandidate: (TmdbMeta) -> Unit,
    onClearOverride: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<TmdbMeta>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            isSearching = true
            results = TmdbClient.searchCandidates(query = initialQuery, kind = kind, limit = 12)
            isSearching = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmoledSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select data", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                if (hasManualOverride) {
                    TextButton(onClick = onClearOverride) {
                        Text("Reset match", color = AccentCyan)
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    label = { Text("Search TMDB") }
                )
                Button(
                    onClick = {
                        scope.launch {
                            isSearching = true
                            results = TmdbClient.searchCandidates(query = query, kind = kind, limit = 12)
                            isSearching = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = AmoledBlack)
                ) {
                    Text("Find")
                }
            }

            if (isSearching) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentCyan)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmoledElevated)
                                .clickable { onSelectCandidate(candidate) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AmoledBlack)
                            ) {
                                if (!candidate.posterPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = candidate.posterPath,
                                        contentDescription = candidate.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val yearSuffix = candidate.year?.let { " ($it)" }.orEmpty()
                                Text(
                                    text = "${candidate.title}$yearSuffix",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = candidate.overview.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = AmoledBorder)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)
    )
}

@Composable
private fun MetaPill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AmoledElevated
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun formatDurationShort(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
