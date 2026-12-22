package app.marlboroadvance.mpvex.ultra

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val UltraBlack = Color(0xFF000000)
private val UltraSurface = Color(0xFF111217)
private val UltraGlass = Color(0xFF1A1B22).copy(alpha = 0.86f)
private val UltraBorder = Color.White.copy(alpha = 0.14f)
private val UltraCyan = Color(0xFF26D0E8)
private val UltraGreen = Color(0xFF22C55E)
private val UltraGold = Color(0xFFF5C518)
private val UltraTextPrimary = Color(0xFFFFFFFF)
private val UltraTextMuted = Color(0xFFD2D4DE)

private fun resolvePresetAccent(mode: String): Color = when (mode) {
    "cyan" -> UltraCyan
    "violet" -> Color(0xFFC04CFF)
    "gold" -> Color(0xFFFFD426)
    "rose" -> Color(0xFFFF3B7F)
    "emerald" -> Color(0xFF1DF28A)
    "blue" -> Color(0xFF3B9CFF)
    else -> UltraCyan
}

private object HeroColorExtractor {
    private val cache = ConcurrentHashMap<String, Color>()

    fun getCached(url: String): Color? = cache[url]

    suspend fun extractGlowColor(context: Context, imageUrl: String): Color {
        cache[imageUrl]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request)
                val drawable = (result as? SuccessResult)?.drawable ?: return@runCatching null

                val width = 32
                val height = 32
                val sample = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val rawBmp = (drawable as? BitmapDrawable)?.bitmap
                val safeBmp = if (rawBmp != null && !rawBmp.isRecycled) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawBmp.config == Bitmap.Config.HARDWARE) {
                        rawBmp.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        rawBmp
                    }
                } else {
                    null
                }

                val canvas = AndroidCanvas(sample)
                if (safeBmp != null) {
                    canvas.drawBitmap(safeBmp, null, Rect(0, 0, width, height), null)
                    if (safeBmp !== rawBmp) safeBmp.recycle()
                } else {
                    drawable.setBounds(0, 0, width, height)
                    drawable.draw(canvas)
                }

                val pixels = IntArray(width * height)
                sample.getPixels(pixels, 0, width, 0, 0, width, height)
                sample.recycle()

                val bucketCount = 24
                val bucketWeights = FloatArray(bucketCount)
                val bucketSin = FloatArray(bucketCount)
                val bucketCos = FloatArray(bucketCount)
                val bucketSatSum = FloatArray(bucketCount)
                val hsv = FloatArray(3)

                for (px in pixels) {
                    val alpha = (px ushr 24) and 0xFF
                    if (alpha < 128) continue
                    android.graphics.Color.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]

                    if (value < 0.20f || sat < 0.16f) continue
                    if (value > 0.96f && sat < 0.14f) continue

                    val bucket = ((hsv[0] / 15f).toInt()).coerceIn(0, bucketCount - 1)
                    val weight = sat * sat * 2.5f * value
                    val rad = Math.toRadians(hsv[0].toDouble())

                    bucketWeights[bucket] += weight
                    bucketSin[bucket] += (sin(rad) * weight).toFloat()
                    bucketCos[bucket] += (cos(rad) * weight).toFloat()
                    bucketSatSum[bucket] += sat * weight
                }

                var bestBucket = 0
                var maxWeight = 0f
                for (i in 0 until bucketCount) {
                    if (bucketWeights[i] > maxWeight) {
                        maxWeight = bucketWeights[i]
                        bestBucket = i
                    }
                }

                if (maxWeight < 1.5f) {
                    return@runCatching UltraCyan
                }

                var avgHue = Math.toDegrees(
                    atan2(
                        bucketSin[bestBucket].toDouble(),
                        bucketCos[bestBucket].toDouble()
                    )
                ).toFloat()
                if (avgHue < 0f) avgHue += 360f

                val boostedSat = (bucketSatSum[bestBucket] / maxWeight).coerceIn(0.68f, 0.94f)
                val neonRgb = android.graphics.Color.HSVToColor(floatArrayOf(avgHue, boostedSat, 1.0f))
                Color(neonRgb)
            }.getOrNull()
        }

        if (extracted != null) {
            cache[imageUrl] = extracted
            return extracted
        }
        return UltraCyan
    }
}

private sealed interface HeroEntry {
    val title: String
    val overview: String
    val backdropUrl: String?
    val eyebrow: String

    data class MovieEntry(val item: MediaItem) : HeroEntry {
        override val title: String get() = item.tmdb?.title ?: item.displayTitle
        override val overview: String get() = item.tmdb?.overview.orEmpty()
        override val backdropUrl: String?
            get() = resolveArtworkUrl(item.tmdb?.backdropPath ?: item.tmdb?.posterPath, "w1280")
        override val eyebrow: String
            get() = if (item.progress?.isInProgress == true) "CONTINUE YOUR STORY" else "FEATURED IN LIBRARY"
    }

    data class SeriesEntry(val group: SeriesGroup) : HeroEntry {
        override val title: String get() = group.tmdb?.title ?: group.title
        override val overview: String get() = group.tmdb?.overview.orEmpty()
        override val backdropUrl: String?
            get() = resolveArtworkUrl(group.tmdb?.backdropPath ?: group.tmdb?.posterPath, "w1280")
        override val eyebrow: String get() = "FEATURED SERIES"
    }
}

@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    selectedTab: Int,
    showRatings: Boolean,
    gridColumns: Int,
    adaptiveColorEnabled: Boolean = true,
    accentThemeMode: String = "adaptive",
    glowIntensity: Int = 2,
    onSelectTab: (Int) -> Unit,
    onOpenMovie: (MediaItem) -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onToggleSeriesWatched: (SeriesGroup, Boolean) -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var extractedHeroColor by remember { mutableStateOf(UltraCyan) }
    val safeCols = gridColumns.coerceIn(2, 3)
    val safeGlowLevel = glowIntensity.coerceIn(1, 3)

    val targetAccent = remember(adaptiveColorEnabled, accentThemeMode, extractedHeroColor) {
        when {
            !adaptiveColorEnabled -> UltraCyan
            accentThemeMode == "adaptive" -> extractedHeroColor
            else -> resolvePresetAccent(accentThemeMode)
        }
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 600),
        label = "ultra_accent_color"
    )

    val ambientTopAlpha = when (safeGlowLevel) {
        1 -> 0.14f
        3 -> 0.34f
        else -> 0.24f
    }

    val heroItems = remember(state.continueWatching, state.movies, state.series) {
        buildList<HeroEntry> {
            state.continueWatching.take(3).forEach { add(HeroEntry.MovieEntry(it)) }
            state.movies.take(5).forEach { movie ->
                if (none { it is HeroEntry.MovieEntry && it.item.id == movie.id }) {
                    add(HeroEntry.MovieEntry(movie))
                }
            }
            state.series.take(3).forEach { add(HeroEntry.SeriesEntry(it)) }
        }.take(6)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UltraBlack)
    ) {
        // Subtle AMOLED ambient light wash spilling below hero banner without altering poster contrast
        if (adaptiveColorEnabled && selectedTab == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(620.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to animatedAccent.copy(alpha = ambientTopAlpha),
                            0.55f to animatedAccent.copy(alpha = ambientTopAlpha * 0.48f),
                            0.82f to animatedAccent.copy(alpha = ambientTopAlpha * 0.14f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }

        when {
            state.isLoading && state.movies.isEmpty() && state.series.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = animatedAccent, strokeWidth = 2.5.dp)
                        Text(
                            text = "Scanning library & fetching HD posters...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UltraTextMuted
                        )
                    }
                }
            }

            state.errorMessage != null && state.movies.isEmpty() && state.series.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = UltraTextPrimary
                        )
                        Button(
                            onClick = onRescan,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = animatedAccent,
                                contentColor = if (animatedAccent.luminance() > 0.48f) UltraBlack else UltraTextPrimary
                            )
                        ) {
                            Text("Retry / Grant Access", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            selectedTab == 3 -> {
                UltraSearchTab(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    movies = state.movies,
                    series = state.series,
                    showRatings = showRatings,
                    gridColumns = safeCols,
                    accentColor = animatedAccent,
                    onOpenMovie = onOpenMovie,
                    onOpenSeries = onOpenSeries,
                    onToggleWatched = onToggleWatched,
                    onToggleSeriesWatched = onToggleSeriesWatched
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 128.dp)
                ) {
                    // Tab 0 = Home (Hero + Continue Watching + Shows + Movies)
                    if (selectedTab == 0) {
                        if (heroItems.isNotEmpty()) {
                            item(key = "hero_banner") {
                                DynamicHeroBanner(
                                    entries = heroItems,
                                    accentColor = animatedAccent,
                                    glowEnabled = adaptiveColorEnabled,
                                    extractFromBanner = adaptiveColorEnabled && accentThemeMode == "adaptive",
                                    glowIntensity = safeGlowLevel,
                                    onAccentExtracted = { extractedHeroColor = it },
                                    onPlay = { entry ->
                                        when (entry) {
                                            is HeroEntry.MovieEntry -> onPlayMedia(entry.item)
                                            is HeroEntry.SeriesEntry -> {
                                                val ep = entry.group.episodes.firstOrNull { it.progress?.isInProgress == true }
                                                    ?: entry.group.episodes.firstOrNull()
                                                if (ep != null) onPlayMedia(ep) else onOpenSeries(entry.group)
                                            }
                                        }
                                    },
                                    onInfo = { entry ->
                                        when (entry) {
                                            is HeroEntry.MovieEntry -> onOpenMovie(entry.item)
                                            is HeroEntry.SeriesEntry -> onOpenSeries(entry.group)
                                        }
                                    },
                                    onRescan = onRescan
                                )
                            }
                        } else {
                            item {
                                Spacer(modifier = Modifier.statusBarsPadding().height(16.dp))
                            }
                        }

                        if (state.continueWatching.isNotEmpty()) {
                            item(key = "continue_watching") {
                                SectionHeader(
                                    title = "Continue watching",
                                    trailingText = "${state.continueWatching.size} in progress"
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.continueWatching, key = { it.id }) { item ->
                                        ContinueWatchingCard(
                                            item = item,
                                            onClick = { onOpenMovie(item) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        if (state.series.isNotEmpty()) {
                            item(key = "shows_header") {
                                SectionHeader(
                                    title = "Shows",
                                    trailingText = state.series.size.toString()
                                )
                            }
                            val seriesRows = state.series.chunked(safeCols)
                            items(seriesRows, key = { row -> "s_${row.first().key}" }) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (i in 0 until safeCols) {
                                        if (i < rowItems.size) {
                                            val group = rowItems[i]
                                            SeriesPosterCard(
                                                group = group,
                                                showRatings = showRatings,
                                                onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                                onClick = { onOpenSeries(group) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        if (state.movies.isNotEmpty()) {
                            item(key = "movies_header") {
                                SectionHeader(
                                    title = "Movies",
                                    trailingText = state.movies.size.toString()
                                )
                            }
                            val movieRows = state.movies.chunked(safeCols)
                            items(movieRows, key = { row -> "m_${row.first().id}" }) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (i in 0 until safeCols) {
                                        if (i < rowItems.size) {
                                            val movie = rowItems[i]
                                            MoviePosterCard(
                                                item = movie,
                                                showRatings = showRatings,
                                                onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                                onClick = { onOpenMovie(movie) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tab 1 = Movies Only
                    if (selectedTab == 1) {
                        item {
                            Spacer(modifier = Modifier.statusBarsPadding().height(8.dp))
                            SectionHeader(
                                title = "Movies",
                                trailingText = state.movies.size.toString()
                            )
                        }
                        val movieRows = state.movies.chunked(safeCols)
                        items(movieRows, key = { row -> "tab_m_${row.first().id}" }) { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                for (i in 0 until safeCols) {
                                    if (i < rowItems.size) {
                                        val movie = rowItems[i]
                                        MoviePosterCard(
                                            item = movie,
                                            showRatings = showRatings,
                                            onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                            onClick = { onOpenMovie(movie) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Tab 2 = Series Only
                    if (selectedTab == 2) {
                        item {
                            Spacer(modifier = Modifier.statusBarsPadding().height(8.dp))
                            SectionHeader(
                                title = "Shows",
                                trailingText = state.series.size.toString()
                            )
                        }
                        val seriesRows = state.series.chunked(safeCols)
                        items(seriesRows, key = { row -> "tab_s_${row.first().key}" }) { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                for (i in 0 until safeCols) {
                                    if (i < rowItems.size) {
                                        val group = rowItems[i]
                                        SeriesPosterCard(
                                            group = group,
                                            showRatings = showRatings,
                                            onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                            onClick = { onOpenSeries(group) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating AMOLED Pill Bottom Navigation Bar
        FloatingUltraBottomBar(
            selectedTab = selectedTab,
            accentColor = animatedAccent,
            glowEnabled = adaptiveColorEnabled,
            onSelectTab = onSelectTab,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        )
    }
}

@Composable
private fun DynamicHeroBanner(
    entries: List<HeroEntry>,
    accentColor: Color,
    glowEnabled: Boolean,
    extractFromBanner: Boolean,
    glowIntensity: Int,
    onAccentExtracted: (Color) -> Unit,
    onPlay: (HeroEntry) -> Unit,
    onInfo: (HeroEntry) -> Unit,
    onRescan: () -> Unit
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { entries.size })
    val safeIndex = pagerState.currentPage.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    val currentUrl = entries.getOrNull(safeIndex)?.backdropUrl

    LaunchedEffect(currentUrl, extractFromBanner) {
        if (!extractFromBanner) return@LaunchedEffect
        val url = currentUrl
        if (url.isNullOrBlank()) {
            onAccentExtracted(UltraCyan)
            return@LaunchedEffect
        }
        HeroColorExtractor.getCached(url)?.let {
            onAccentExtracted(it)
            return@LaunchedEffect
        }
        val color = HeroColorExtractor.extractGlowColor(context, url)
        onAccentExtracted(color)
    }

    LaunchedEffect(entries.size) {
        if (entries.size > 1) {
            while (true) {
                delay(6_000L)
                val next = (pagerState.currentPage + 1) % entries.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val heroTintAlpha = when (glowIntensity) {
        1 -> 0.16f
        3 -> 0.36f
        else -> 0.25f
    }
    val bloomAlpha = when (glowIntensity) {
        1 -> 0.42f
        3 -> 0.85f
        else -> 0.64f
    }
    val spreadX = when (glowIntensity) {
        1 -> 14f
        3 -> 26f
        else -> 20f
    }
    val spreadY = when (glowIntensity) {
        1 -> 10f
        3 -> 18f
        else -> 14f
    }
    val eyebrowShadowBlur = when (glowIntensity) {
        1 -> 12f
        3 -> 28f
        else -> 20f
    }
    val onAccentColor = if (accentColor.luminance() > 0.48f) UltraBlack else UltraTextPrimary
    val eyebrowColor = if (glowEnabled) lerp(accentColor, Color.White, 0.22f) else UltraCyan

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(430.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val entry = entries[page]
            Box(modifier = Modifier.fillMaxSize()) {
                if (!entry.backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entry.backdropUrl,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(UltraSurface)
                    )
                }

                // Base AMOLED gradient overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to UltraBlack.copy(alpha = 0.50f),
                                0.30f to Color.Transparent,
                                0.68f to UltraBlack.copy(alpha = 0.78f),
                                1.0f to UltraBlack
                            )
                        )
                )

                // Bright luminous tint layer matched to the active movie color
                if (glowEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to accentColor.copy(alpha = heroTintAlpha * 0.25f),
                                    0.42f to Color.Transparent,
                                    0.74f to accentColor.copy(alpha = heroTintAlpha),
                                    1.0f to accentColor.copy(alpha = heroTintAlpha * 0.45f)
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = entry.eyebrow,
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = if (glowEnabled) {
                                Shadow(
                                    color = accentColor.copy(alpha = 0.90f),
                                    offset = Offset.Zero,
                                    blurRadius = eyebrowShadowBlur
                                )
                            } else {
                                null
                            }
                        ),
                        color = eyebrowColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = UltraTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.overview.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = entry.overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = UltraTextPrimary.copy(alpha = 0.92f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing Play Button (same exact size & shape, bright radial light behind)
                            Box(
                                modifier = Modifier.drawBehind {
                                    if (glowEnabled) {
                                        val sx = spreadX.dp.toPx()
                                        val sy = spreadY.dp.toPx()
                                        drawRoundRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    accentColor.copy(alpha = bloomAlpha),
                                                    accentColor.copy(alpha = bloomAlpha * 0.42f),
                                                    Color.Transparent
                                                ),
                                                center = Offset(size.width / 2f, size.height / 2f),
                                                radius = (size.width / 2f) + sx
                                            ),
                                            topLeft = Offset(-sx, -sy),
                                            size = Size(size.width + sx * 2f, size.height + sy * 2f),
                                            cornerRadius = CornerRadius(size.height + sy, size.height + sy)
                                        )
                                        drawRoundRect(
                                            color = accentColor.copy(alpha = (bloomAlpha * 0.50f).coerceAtMost(0.48f)),
                                            topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                                            size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                                            cornerRadius = CornerRadius(size.height, size.height)
                                        )
                                    }
                                }
                            ) {
                                Button(
                                    onClick = { onPlay(entry) },
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 11.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = onAccentColor
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play", fontWeight = FontWeight.Bold)
                                }
                            }

                            Surface(
                                onClick = { onInfo(entry) },
                                shape = CircleShape,
                                color = UltraGlass,
                                modifier = Modifier
                                    .size(44.dp)
                                    .border(
                                        1.dp,
                                        if (glowEnabled) accentColor.copy(alpha = 0.45f) else UltraBorder,
                                        CircleShape
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Details",
                                        tint = UltraTextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        if (entries.size > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(entries.size) { index ->
                                    val active = index == pagerState.currentPage
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (active) 20.dp else 6.dp)
                                            .drawBehind {
                                                if (active && glowEnabled) {
                                                    val pad = 5.dp.toPx()
                                                    drawRoundRect(
                                                        color = accentColor.copy(alpha = bloomAlpha * 0.55f),
                                                        topLeft = Offset(-pad, -pad),
                                                        size = Size(size.width + pad * 2f, size.height + pad * 2f),
                                                        cornerRadius = CornerRadius(size.height + pad, size.height + pad)
                                                    )
                                                }
                                            }
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    active && glowEnabled -> lerp(accentColor, Color.White, 0.30f)
                                                    active -> UltraTextPrimary
                                                    else -> UltraTextPrimary.copy(alpha = 0.35f)
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Bar overlay: Rescan button only
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onRescan,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(UltraBlack.copy(alpha = 0.55f))
                    .border(
                        1.dp,
                        if (glowEnabled) accentColor.copy(alpha = 0.38f) else UltraBorder,
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Rescan library",
                    tint = UltraTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: MediaItem,
    onClick: () -> Unit
) {
    val posterUrl = resolveArtworkUrl(item.tmdb?.posterPath ?: item.tmdb?.backdropPath, "w500")
    val fraction = item.progress?.progressFraction ?: 0f

    Box(
        modifier = Modifier
            .width(142.dp)
            .aspectRatio(0.58f)
            .clip(RoundedCornerShape(20.dp))
            .background(UltraSurface)
            .border(0.8.dp, UltraBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl,
                contentDescription = item.tmdb?.title ?: item.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.52f to Color.Transparent,
                        0.82f to UltraBlack.copy(alpha = 0.78f),
                        1.0f to UltraBlack.copy(alpha = 0.96f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 14.dp)
        ) {
            Text(
                text = item.tmdb?.title ?: item.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = UltraTextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            item.tmdb?.year?.takeIf { it.isNotBlank() }?.let { year ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = year,
                    style = MaterialTheme.typography.bodySmall,
                    color = UltraTextMuted
                )
            }
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.05f, 1f) },
            color = UltraGreen,
            trackColor = Color.White.copy(alpha = 0.22f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp)
        )
    }
}

@Composable
private fun MoviePosterCard(
    item: MediaItem,
    showRatings: Boolean,
    onToggleWatched: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterUrl = resolveArtworkUrl(item.tmdb?.posterPath ?: item.tmdb?.backdropPath, "w500")
    val isWatched = item.progress?.completed == true
    val progressFraction = item.progress?.progressFraction ?: 0f

    PosterCardFrame(
        title = item.tmdb?.title ?: item.displayTitle,
        year = item.tmdb?.year,
        rating = if (showRatings) item.tmdb?.voteAverage else null,
        posterUrl = posterUrl,
        isWatched = isWatched,
        progressFraction = progressFraction,
        onToggleWatched = { onToggleWatched(!isWatched) },
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun SeriesPosterCard(
    group: SeriesGroup,
    showRatings: Boolean,
    onToggleWatched: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterUrl = resolveArtworkUrl(group.tmdb?.posterPath ?: group.tmdb?.backdropPath, "w500")
    val isWatched = group.episodes.isNotEmpty() && group.episodes.all { it.progress?.completed == true }
    val progressFraction = remember(group.episodes) {
        if (group.episodes.isEmpty()) {
            0f
        } else {
            val total = group.episodes.sumOf { (it.progress?.progressFraction ?: 0f).toDouble() }
            (total / group.episodes.size).toFloat().coerceIn(0f, 1f)
        }
    }

    PosterCardFrame(
        title = group.tmdb?.title ?: group.title,
        year = group.tmdb?.year ?: "${group.episodeCount} eps",
        rating = if (showRatings) group.tmdb?.voteAverage else null,
        posterUrl = posterUrl,
        isWatched = isWatched,
        progressFraction = progressFraction,
        onToggleWatched = { onToggleWatched(!isWatched) },
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun PosterCardFrame(
    title: String,
    year: String?,
    rating: Double?,
    posterUrl: String?,
    isWatched: Boolean,
    progressFraction: Float,
    onToggleWatched: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.57f)
            .clip(cardShape)
            .background(UltraSurface)
            .border(0.8.dp, UltraBorder, cardShape)
            .clickable(onClick = onClick)
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Smooth deep AMOLED bottom fade so bright title & year sit cleanly inside the poster
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to UltraBlack.copy(alpha = 0.14f),
                        0.50f to Color.Transparent,
                        0.76f to UltraBlack.copy(alpha = 0.78f),
                        0.90f to UltraBlack.copy(alpha = 0.95f),
                        1.0f to UltraBlack
                    )
                )
        )

        // Top-left Watched toggle circle (Green tick when watched)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(11.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (isWatched) UltraGreen.copy(alpha = 0.28f)
                    else Color(0xFF2B2D33).copy(alpha = 0.68f)
                )
                .border(
                    1.dp,
                    if (isWatched) UltraGreen else Color.White.copy(alpha = 0.16f),
                    CircleShape
                )
                .clickable(onClick = onToggleWatched),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isWatched) Icons.Filled.Check else Icons.Outlined.VisibilityOff,
                contentDescription = if (isWatched) "Watched" else "Mark as watched",
                tint = if (isWatched) UltraGreen else UltraTextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        // Top-right "★ 7.4" frosted rounded badge
        if (rating != null && rating > 0.0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF2B2D33).copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(11.dp)
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "★",
                        color = UltraGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", rating),
                        color = UltraTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom Bright Title & Release Year inside poster
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
        ) {
            Text(
                text = title,
                color = UltraTextPrimary,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!year.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = year,
                    color = UltraTextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Thin Green Progress Bar at very bottom of poster
        if (progressFraction > 0.01f) {
            LinearProgressIndicator(
                progress = { progressFraction.coerceIn(0f, 1f) },
                color = UltraGreen,
                trackColor = Color.White.copy(alpha = 0.20f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailingText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = UltraTextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelMedium,
            color = UltraTextMuted,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FloatingUltraBottomBar(
    selectedTab: Int,
    accentColor: Color,
    glowEnabled: Boolean,
    onSelectTab: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = UltraGlass,
        shadowElevation = 12.dp,
        modifier = modifier.border(
            1.dp,
            if (glowEnabled) accentColor.copy(alpha = 0.30f) else UltraBorder,
            RoundedCornerShape(999.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavPill(
                selected = selectedTab == 0,
                icon = Icons.Filled.Home,
                label = "Home",
                onClick = { onSelectTab(0) }
            )
            BottomNavPill(
                selected = selectedTab == 1,
                icon = Icons.Filled.Movie,
                label = "Movies",
                onClick = { onSelectTab(1) }
            )
            BottomNavPill(
                selected = selectedTab == 2,
                icon = Icons.Filled.Tv,
                label = "Shows",
                onClick = { onSelectTab(2) }
            )
            BottomNavPill(
                selected = selectedTab == 3,
                icon = Icons.Filled.Search,
                label = "Search",
                onClick = { onSelectTab(3) }
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = UltraTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavPill(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) UltraTextPrimary else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (selected) 14.dp else 10.dp,
                vertical = 9.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) UltraBlack else UltraTextPrimary,
                modifier = Modifier.size(20.dp)
            )
            if (selected) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = UltraBlack,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun UltraSearchTab(
    query: String,
    onQueryChange: (String) -> Unit,
    movies: List<MediaItem>,
    series: List<SeriesGroup>,
    showRatings: Boolean,
    gridColumns: Int,
    accentColor: Color,
    onOpenMovie: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onToggleSeriesWatched: (SeriesGroup, Boolean) -> Unit
) {
    val trimmed = query.trim().lowercase(Locale.ROOT)
    val safeCols = gridColumns.coerceIn(2, 3)

    val filteredMovies = remember(movies, trimmed) {
        if (trimmed.isBlank()) movies else movies.filter {
            (it.tmdb?.title ?: it.displayTitle).lowercase(Locale.ROOT).contains(trimmed)
        }
    }
    val filteredSeries = remember(series, trimmed) {
        if (trimmed.isBlank()) series else series.filter {
            (it.tmdb?.title ?: it.title).lowercase(Locale.ROOT).contains(trimmed)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Search movies & shows...", color = UltraTextMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = accentColor) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = UltraTextMuted)
                        }
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = UltraTextPrimary,
                    unfocusedTextColor = UltraTextPrimary,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = UltraBorder,
                    focusedContainerColor = UltraSurface,
                    unfocusedContainerColor = UltraSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        if (filteredSeries.isNotEmpty()) {
            item {
                SectionHeader(title = "Shows", trailingText = filteredSeries.size.toString())
            }
            items(filteredSeries.chunked(safeCols), key = { "search_s_${it.first().key}" }) { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until safeCols) {
                        if (i < rowItems.size) {
                            val group = rowItems[i]
                            SeriesPosterCard(
                                group = group,
                                showRatings = showRatings,
                                onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                onClick = { onOpenSeries(group) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (filteredMovies.isNotEmpty()) {
            item {
                SectionHeader(title = "Movies", trailingText = filteredMovies.size.toString())
            }
            items(filteredMovies.chunked(safeCols), key = { "search_m_${it.first().id}" }) { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until safeCols) {
                        if (i < rowItems.size) {
                            val movie = rowItems[i]
                            MoviePosterCard(
                                item = movie,
                                showRatings = showRatings,
                                onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                onClick = { onOpenMovie(movie) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
