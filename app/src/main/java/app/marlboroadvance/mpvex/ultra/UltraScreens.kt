package app.marlboroadvance.mpvex.ultra

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val UltraBlack = Color(0xFF000000)
private val UltraSurface = Color(0xFF111217)
private val UltraGlass = Color(0xFF1A1B22).copy(alpha = 0.86f)
private val UltraBorder = Color.White.copy(alpha = 0.14f)
private val UltraCyan = Color(0xFF26D0E8)
private val UltraGreen = Color(0xFF22C55E)
private val UltraGold = Color(0xFFF5C518)
private val UltraTextPrimary = Color(0xFFFFFFFF)
private val UltraTextMuted = Color(0xFFD2D4DE)

internal data class AccentPresetOption(
    val key: String,
    val label: String,
    val swatch: Color
)

internal val ultraAccentPresets = listOf(
    AccentPresetOption("adaptive", "Auto", UltraCyan),
    AccentPresetOption("cyan", "Cyan", Color(0xFF26D0E8)),
    AccentPresetOption("violet", "Violet", Color(0xFFC04CFF)),
    AccentPresetOption("gold", "Gold", Color(0xFFFFD426)),
    AccentPresetOption("rose", "Rose", Color(0xFFFF3B7F)),
    AccentPresetOption("emerald", "Emerald", Color(0xFF1DF28A)),
    AccentPresetOption("blue", "Blue", Color(0xFF3B9CFF)),
    AccentPresetOption("red", "Red", Color(0xFFFF2E43)),
    AccentPresetOption("orange", "Orange", Color(0xFFFF7A18)),
    AccentPresetOption("lime", "Lime", Color(0xFFA3FF12)),
    AccentPresetOption("magenta", "Magenta", Color(0xFFFF2CF5)),
    AccentPresetOption("teal", "Teal", Color(0xFF00F5D4))
)

internal fun resolvePresetAccent(mode: String): Color =
    ultraAccentPresets.firstOrNull { it.key == mode }?.swatch ?: UltraCyan

internal fun glowIntensityToPercent(level: Int): Int = when (level.coerceIn(1, 3)) {
    1 -> 30
    3 -> 100
    else -> 65
}

internal fun interpolateGlowValue(
    percent: Int,
    at0: Float,
    at30: Float,
    at65: Float,
    at100: Float
): Float {
    val t = percent.coerceIn(0, 100)
    return when {
        t <= 30 -> at0 + (at30 - at0) * (t / 30f)
        t <= 65 -> at30 + (at65 - at30) * ((t - 30f) / 35f)
        else -> at65 + (at100 - at65) * ((t - 65f) / 35f)
    }
}

internal data class UltraThemePalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val cardSurface: Color,
    val glassBar: Color,
    val borderTint: Color
)

internal fun deriveUltraThemePaletteForPercent(accent: Color, glowPercent: Int): UltraThemePalette {
    val safePct = glowPercent.coerceIn(0, 100)
    if (safePct == 0) {
        return UltraThemePalette(
            bgTop = UltraBlack,
            bgMid = UltraBlack,
            bgBottom = UltraBlack,
            cardSurface = Color(0xFF13141B),
            glassBar = Color(0xFF181922).copy(alpha = 0.90f),
            borderTint = Color.White.copy(alpha = 0.14f)
        )
    }

    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val hue = hsv[0]
    val isYellowGreen = hue in 42f..170f
    val hueDim = if (isYellowGreen) 0.82f else 1.0f

    val baseVal = interpolateGlowValue(safePct, 0f, 0.22f, 0.38f, 0.50f) * hueDim
    val baseSat = interpolateGlowValue(safePct, 0f, 0.64f, 0.78f, 0.86f)

    val bgTop = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(
                hue,
                (baseSat * 1.06f).coerceAtMost(0.92f),
                (baseVal * 1.18f).coerceAtMost(0.58f)
            )
        )
    )
    val bgMid = Color(
        android.graphics.Color.HSVToColor(floatArrayOf(hue, baseSat, baseVal))
    )
    val bgBottom = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(
                (hue + 14f) % 360f,
                (baseSat * 0.98f).coerceAtMost(0.86f),
                (baseVal * 0.78f).coerceAtMost(0.45f)
            )
        )
    )

    val rampToSoft = (safePct / 30f).coerceAtMost(1f)
    val rampToBright = (safePct / 65f).coerceAtMost(1f)
    val cardSurface = lerp(Color(0xFF13141B), bgTop, 0.56f * rampToSoft)
    val glassBar = lerp(Color(0xFF181922), bgMid, 0.78f * rampToSoft).copy(alpha = 0.90f)
    val borderAlpha = interpolateGlowValue(safePct, 0.14f, 0.24f, 0.30f, 0.36f)
    val borderTint = lerp(Color.White, accent, 0.60f * rampToBright).copy(alpha = borderAlpha)

    return UltraThemePalette(
        bgTop = bgTop,
        bgMid = bgMid,
        bgBottom = bgBottom,
        cardSurface = cardSurface,
        glassBar = glassBar,
        borderTint = borderTint
    )
}

internal fun deriveUltraThemePalette(accent: Color, glowIntensity: Int): UltraThemePalette =
    deriveUltraThemePaletteForPercent(accent, glowIntensityToPercent(glowIntensity))

internal fun buildCachedImageRequest(
    context: Context,
    url: String,
    crossfade: Boolean = false
): ImageRequest = ImageRequest.Builder(context)
    .data(url)
    .diskCacheKey(url)
    .memoryCacheKey(url)
    .placeholderMemoryCacheKey(url)
    .diskCachePolicy(CachePolicy.ENABLED)
    .memoryCachePolicy(CachePolicy.ENABLED)
    .networkCachePolicy(CachePolicy.ENABLED)
    .crossfade(crossfade)
    .build()

internal object UltraImagePrefetcher {
    private val succeededWarmUrls = ConcurrentHashMap.newKeySet<String>()
    private val succeededDiskUrls = ConcurrentHashMap.newKeySet<String>()
    private val inFlightUrls = ConcurrentHashMap.newKeySet<String>()

    fun clearSessionTracking() {
        succeededWarmUrls.clear()
        succeededDiskUrls.clear()
        inFlightUrls.clear()
    }

    suspend fun prefetchLibrary(context: Context, state: UltraLibraryState) {
        val appContext = context.applicationContext

        val posterUrls = buildList {
            state.continueWatching.forEach { item ->
                resolveArtworkUrl(item.tmdb?.posterPath ?: item.tmdb?.backdropPath, "w500")?.let { add(it) }
            }
            state.series.forEach { group ->
                resolveArtworkUrl(group.tmdb?.posterPath ?: group.tmdb?.backdropPath, "w500")?.let { add(it) }
            }
            state.movies.forEach { movie ->
                resolveArtworkUrl(movie.tmdb?.posterPath ?: movie.tmdb?.backdropPath, "w500")?.let { add(it) }
            }
        }.distinct()

        prefetchUrls(
            context = appContext,
            urls = posterUrls,
            maxParallel = 4,
            warmMemory = true
        )

        val backdropUrls = buildList {
            state.continueWatching.forEach { item ->
                resolveArtworkUrl(item.tmdb?.backdropPath ?: item.tmdb?.posterPath, "w780")?.let { add(it) }
            }
            state.series.forEach { group ->
                resolveArtworkUrl(group.tmdb?.backdropPath ?: group.tmdb?.posterPath, "w780")?.let { add(it) }
            }
            state.movies.forEach { movie ->
                resolveArtworkUrl(movie.tmdb?.backdropPath ?: movie.tmdb?.posterPath, "w780")?.let { add(it) }
            }
        }.distinct()

        prefetchUrls(
            context = appContext,
            urls = backdropUrls,
            maxParallel = 3,
            warmMemory = false
        )
    }

    suspend fun prefetchSeasonStills(context: Context, episodes: List<TmdbEpisodeMeta>) {
        val urls = episodes.mapNotNull { resolveArtworkUrl(it.stillPath, tmdbSize = "w780") }.distinct()
        prefetchUrls(
            context = context.applicationContext,
            urls = urls,
            maxParallel = 3,
            warmMemory = false
        )
    }

    suspend fun prefetchUrls(
        context: Context,
        urls: List<String>,
        maxParallel: Int = 4,
        warmMemory: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val pending = urls.distinct().filter { url ->
            url.isNotBlank() && if (warmMemory) {
                url !in succeededWarmUrls
            } else {
                url !in succeededDiskUrls
            }
        }
        if (pending.isEmpty()) return@withContext

        val imageLoader = Coil.imageLoader(context)
        val semaphore = Semaphore(maxParallel.coerceIn(1, 6))

        coroutineScope {
            pending.map { url ->
                async {
                    if (!inFlightUrls.add(url)) return@async
                    try {
                        semaphore.withPermit {
                            val request = ImageRequest.Builder(context)
                                .data(url)
                                .diskCacheKey(url)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .networkCachePolicy(CachePolicy.ENABLED)
                                .apply {
                                    if (warmMemory) {
                                        memoryCacheKey(url)
                                        memoryCachePolicy(CachePolicy.ENABLED)
                                    } else {
                                        memoryCachePolicy(CachePolicy.DISABLED)
                                    }
                                }
                                .build()

                            val result = runCatching { imageLoader.execute(request) }.getOrNull()
                            if (result is SuccessResult) {
                                succeededDiskUrls.add(url)
                                if (warmMemory) {
                                    succeededWarmUrls.add(url)
                                }
                            }
                        }
                    } finally {
                        inFlightUrls.remove(url)
                    }
                }
            }.awaitAll()
        }
    }
}

internal object HeroColorExtractor {
    private val cache = ConcurrentHashMap<String, Color>()

    fun getCached(url: String): Color? = cache[url]

    suspend fun extractGlowColor(context: Context, imageUrl: String): Color {
        cache[imageUrl]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .diskCacheKey(imageUrl)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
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

                val boostedSat = (bucketSatSum[bestBucket] / maxWeight).coerceIn(0.78f, 0.98f)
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
    val uniqueKey: String
    val title: String
    val overview: String
    val backdropUrl: String?
    val eyebrow: String

    data class MovieEntry(val item: MediaItem) : HeroEntry {
        override val uniqueKey: String get() = "m_${item.id}"
        override val title: String get() = item.tmdb?.title ?: item.displayTitle
        override val overview: String get() = item.tmdb?.overview.orEmpty()
        override val backdropUrl: String?
            get() = resolveArtworkUrl(item.tmdb?.backdropPath ?: item.tmdb?.posterPath, "w1280")
        override val eyebrow: String
            get() = if (item.progress?.isInProgress == true) "CONTINUE YOUR STORY" else "FEATURED IN LIBRARY"
    }

    data class SeriesEntry(val group: SeriesGroup) : HeroEntry {
        override val uniqueKey: String get() = "s_${group.key}"
        override val title: String get() = group.tmdb?.title ?: group.title
        override val overview: String get() = group.tmdb?.overview.orEmpty()
        override val backdropUrl: String?
            get() = resolveArtworkUrl(group.tmdb?.backdropPath ?: group.tmdb?.posterPath, "w1280")
        override val eyebrow: String get() = "FEATURED SERIES"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltraLibraryScreen(
    state: UltraLibraryState,
    selectedTab: Int,
    showRatings: Boolean,
    gridColumns: Int,
    adaptiveColorEnabled: Boolean = true,
    accentThemeMode: String = "adaptive",
    glowIntensity: Int = 2,
    glowStrengthPercent: Int = glowIntensityToPercent(glowIntensity),
    hasStoragePermission: Boolean = true,
    permissionDenied: Boolean = false,
    heroSessionSeed: Long = remember { Random.nextLong() },
    initialAccentColor: Color = UltraCyan,
    onAccentColorChanged: (Color) -> Unit = {},
    onSelectTab: (Int) -> Unit,
    onOpenMovie: (MediaItem) -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onToggleSeriesWatched: (SeriesGroup, Boolean) -> Unit,
    onRenameMedia: (MediaItem, String) -> Unit = { _, _ -> },
    onShareMedia: (MediaItem) -> Unit = {},
    onDeleteMedia: (MediaItem) -> Unit = {},
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItem?>(null) }
    var selectedFolder by remember { mutableStateOf<FolderGroup?>(null) }

    val introPrefs = remember(context) {
        context.getSharedPreferences("mpvex_ultra_intro", Context.MODE_PRIVATE)
    }
    var showGojoIntro by remember {
        mutableStateOf(!introPrefs.getBoolean("gojo_intro_shown", false))
    }

    val safeTabCount = 5
    val tabPagerState = rememberPagerState(
        initialPage = selectedTab.coerceIn(0, safeTabCount - 1),
        pageCount = { safeTabCount }
    )

    // Sync pager -> parent only when page has fully settled (prevents mid-swipe fighting)
    LaunchedEffect(tabPagerState.settledPage) {
        val settled = tabPagerState.settledPage
        if (selectedTab != settled) {
            onSelectTab(settled)
        }
        if (settled != 3) {
            selectedFolder = null
        }
    }

    // Sync external selectedTab changes -> pager (without fighting active scroll)
    LaunchedEffect(selectedTab) {
        val target = selectedTab.coerceIn(0, safeTabCount - 1)
        if (!tabPagerState.isScrollInProgress && tabPagerState.settledPage != target) {
            tabPagerState.scrollToPage(target)
        }
    }

    val heroColors = remember { mutableStateMapOf<String, Color>() }
    val safeCols = gridColumns.coerceIn(2, 3)
    val safeGlowPercent = glowStrengthPercent.coerceIn(0, 100)
    val effectiveGlowEnabled = adaptiveColorEnabled && safeGlowPercent > 0

    val heroCandidates = remember(state.continueWatching, state.movies, state.series) {
        val map = LinkedHashMap<String, HeroEntry>()
        state.continueWatching.forEach { map.putIfAbsent("m_${it.id}", HeroEntry.MovieEntry(it)) }
        state.movies.forEach { map.putIfAbsent("m_${it.id}", HeroEntry.MovieEntry(it)) }
        state.series.forEach { map.putIfAbsent("s_${it.key}", HeroEntry.SeriesEntry(it)) }
        val all = map.values.toList()
        val withArt = all.filter { !it.backdropUrl.isNullOrBlank() }
        if (withArt.isNotEmpty()) withArt else all
    }
    val sortedCandidateKeys = remember(heroCandidates) {
        heroCandidates.map { it.uniqueKey }.sorted()
    }
    val heroOrderKeys = remember(sortedCandidateKeys, heroSessionSeed) {
        sortedCandidateKeys.shuffled(Random(heroSessionSeed)).take(6)
    }
    val heroItems = remember(heroCandidates, heroOrderKeys) {
        val lookup = heroCandidates.associateBy { it.uniqueKey }
        heroOrderKeys.mapNotNull { lookup[it] }
    }

    val heroPagerState = rememberPagerState(pageCount = { heroItems.size.coerceAtLeast(1) })
    val extractFromBanner = adaptiveColorEnabled && accentThemeMode == "adaptive"
    val heroUrls = remember(heroItems) { heroItems.mapNotNull { it.backdropUrl }.distinct() }

    LaunchedEffect(heroUrls, extractFromBanner) {
        if (heroUrls.isEmpty()) return@LaunchedEffect
        coroutineScope {
            val semaphore = Semaphore(3)
            heroUrls.map { url ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        UltraImagePrefetcher.prefetchUrls(
                            context = context,
                            urls = listOf(url),
                            maxParallel = 1,
                            warmMemory = true
                        )
                        if (extractFromBanner) {
                            val cached = HeroColorExtractor.getCached(url)
                            val color = cached ?: HeroColorExtractor.extractGlowColor(context, url)
                            withContext(Dispatchers.Main) {
                                heroColors[url] = color
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }

    val currentPage = if (heroItems.isEmpty()) 0 else heroPagerState.currentPage.coerceIn(0, heroItems.lastIndex)
    val pageOffset = if (heroItems.size <= 1) 0f else heroPagerState.currentPageOffsetFraction
    val neighborPage = when {
        heroItems.isEmpty() -> 0
        pageOffset > 0f -> (currentPage + 1).coerceAtMost(heroItems.lastIndex)
        pageOffset < 0f -> (currentPage - 1).coerceAtLeast(0)
        else -> currentPage
    }

    val fallbackAdaptive = if (initialAccentColor != UltraCyan) initialAccentColor else UltraCyan
    val currentPageColor = heroItems.getOrNull(currentPage)?.backdropUrl?.let {
        heroColors[it] ?: HeroColorExtractor.getCached(it)
    } ?: fallbackAdaptive
    val neighborPageColor = heroItems.getOrNull(neighborPage)?.backdropUrl?.let {
        heroColors[it] ?: HeroColorExtractor.getCached(it)
    } ?: currentPageColor
    val easedPageBlend = FastOutSlowInEasing.transform(abs(pageOffset).coerceIn(0f, 1f))
    val liveHeroAccent = lerp(currentPageColor, neighborPageColor, easedPageBlend)

    val targetAccent = when {
        !adaptiveColorEnabled -> UltraCyan
        accentThemeMode == "adaptive" -> liveHeroAccent
        else -> resolvePresetAccent(accentThemeMode)
    }

    LaunchedEffect(targetAccent) {
        onAccentColorChanged(targetAccent)
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "ultra_accent_color"
    )

    val rawPalette = remember(targetAccent, safeGlowPercent) {
        deriveUltraThemePaletteForPercent(targetAccent, safeGlowPercent)
    }
    val animBgTop by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgTop else UltraBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ultra_bg_top"
    )
    val animBgMid by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgMid else UltraBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ultra_bg_mid"
    )
    val animBgBottom by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgBottom else UltraBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ultra_bg_bottom"
    )
    val animCardSurface by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.cardSurface else UltraSurface,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "ultra_card_surface"
    )
    val animGlassBar by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.glassBar else UltraGlass,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "ultra_glass_bar"
    )
    val animBorderTint by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.borderTint else UltraBorder,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "ultra_border_tint"
    )

    val activePalette = UltraThemePalette(
        bgTop = animBgTop,
        bgMid = animBgMid,
        bgBottom = animBgBottom,
        cardSurface = animCardSurface,
        glassBar = animGlassBar,
        borderTint = animBorderTint
    )

    val infiniteMotion = rememberInfiniteTransition(label = "ultra_ambient_motion")
    val driftProgress by infiniteMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ultra_orb_drift"
    )
    val orbAlpha = interpolateGlowValue(safeGlowPercent, 0f, 0.22f, 0.38f, 0.50f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                if (effectiveGlowEnabled) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to activePalette.bgTop,
                            0.44f to activePalette.bgMid,
                            1.0f to activePalette.bgBottom
                        )
                    )
                    if (orbAlpha > 0.005f) {
                        val motionShift = if (tabPagerState.settledPage == 0) pageOffset * 0.34f else 0f
                        val wave = sin(driftProgress * Math.PI).toFloat()
                        val orb1Center = Offset(
                            x = size.width * (0.18f + 0.62f * driftProgress + motionShift),
                            y = size.height * (0.48f + 0.10f * wave)
                        )
                        val orb2Center = Offset(
                            x = size.width * (0.84f - 0.60f * driftProgress - motionShift * 0.7f),
                            y = size.height * (0.84f - 0.08f * wave)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animatedAccent.copy(alpha = orbAlpha),
                                    animatedAccent.copy(alpha = orbAlpha * 0.34f),
                                    Color.Transparent
                                ),
                                center = orb1Center,
                                radius = size.width * 0.94f
                            ),
                            radius = size.width * 0.94f,
                            center = orb1Center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animatedAccent.copy(alpha = orbAlpha * 0.78f),
                                    Color.Transparent
                                ),
                                center = orb2Center,
                                radius = size.width * 0.88f
                            ),
                            radius = size.width * 0.88f,
                            center = orb2Center
                        )
                    }
                } else {
                    drawRect(color = UltraBlack)
                }
            }
    ) {
        when {
            // Permission dialog ke time GIF aur 11s timer bilkul start nahi hoga
            !hasStoragePermission && !permissionDenied -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Allow storage permission to load your library...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UltraTextMuted
                    )
                }
            }

            // Permission milne ke baad hi GIF + 0% -> 100% progress bar exact 11 sec ke liye chalega
            hasStoragePermission && showGojoIntro && state.errorMessage == null -> {
                GojoLoadingOverlay(
                    modifier = Modifier.fillMaxSize(),
                    accentColor = animatedAccent,
                    durationMillis = 11_000,
                    isLoading = state.isLoading,
                    onFinished = {
                        introPrefs.edit().putBoolean("gojo_intro_shown", true).apply()
                        showGojoIntro = false
                    }
                )
            }

            // Agar 11 sec ke baad bhi scan chal raha ho to GIF nahi, clean spinner dikhega
            state.isLoading && state.movies.isEmpty() && state.series.isEmpty() && state.folders.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = animatedAccent,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = "Scanning library...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UltraTextMuted
                        )
                    }
                }
            }

            state.errorMessage != null && state.movies.isEmpty() && state.series.isEmpty() && state.folders.isEmpty() -> {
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

            else -> {
                HorizontalPager(
                    state = tabPagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1
                ) { page ->
                    when (page) {
                        0 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 128.dp)
                            ) {
                                if (heroItems.isNotEmpty()) {
                                    item(key = "hero_banner") {
                                        DynamicHeroBanner(
                                            entries = heroItems,
                                            pagerState = heroPagerState,
                                            accentColor = animatedAccent,
                                            palette = activePalette,
                                            glowEnabled = effectiveGlowEnabled,
                                            glowIntensity = glowIntensity,
                                            glowStrengthPercent = safeGlowPercent,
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
                                                    surfaceColor = activePalette.cardSurface,
                                                    borderColor = activePalette.borderTint,
                                                    onClick = { onOpenMovie(item) },
                                                    onLongClick = { actionTarget = item }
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
                                                        surfaceColor = activePalette.cardSurface,
                                                        borderColor = activePalette.borderTint,
                                                        onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                                        onClick = { onOpenSeries(group) },
                                                        onLongClick = { group.episodes.firstOrNull()?.let { actionTarget = it } },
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
                                                        surfaceColor = activePalette.cardSurface,
                                                        borderColor = activePalette.borderTint,
                                                        onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                                        onClick = { onOpenMovie(movie) },
                                                        onLongClick = { actionTarget = movie },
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

                        1 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 128.dp)
                            ) {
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
                                                    surfaceColor = activePalette.cardSurface,
                                                    borderColor = activePalette.borderTint,
                                                    onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                                    onClick = { onOpenMovie(movie) },
                                                    onLongClick = { actionTarget = movie },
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

                        2 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 128.dp)
                            ) {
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
                                                    surfaceColor = activePalette.cardSurface,
                                                    borderColor = activePalette.borderTint,
                                                    onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                                    onClick = { onOpenSeries(group) },
                                                    onLongClick = { group.episodes.firstOrNull()?.let { actionTarget = it } },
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

                        3 -> {
                            UltraFoldersTab(
                                folders = state.folders,
                                activeFolder = selectedFolder,
                                accentColor = animatedAccent,
                                palette = activePalette,
                                onSelectFolder = { selectedFolder = it },
                                onBackFromFolder = { selectedFolder = null },
                                onPlayVideo = onPlayMedia,
                                onVideoMenu = { actionTarget = it }
                            )
                        }

                        else -> {
                            UltraSearchTab(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                movies = state.movies,
                                series = state.series,
                                showRatings = showRatings,
                                gridColumns = safeCols,
                                accentColor = animatedAccent,
                                palette = activePalette,
                                onOpenMovie = onOpenMovie,
                                onOpenSeries = onOpenSeries,
                                onToggleWatched = onToggleWatched,
                                onToggleSeriesWatched = onToggleSeriesWatched,
                                onLongPressMedia = { actionTarget = it }
                            )
                        }
                    }
                }
            }
        }

        val showBottomBar = hasStoragePermission &&
            !showGojoIntro &&
            state.errorMessage == null &&
            !(state.isLoading && state.movies.isEmpty() && state.series.isEmpty() && state.folders.isEmpty())

        if (showBottomBar) {
            FloatingUltraBottomBar(
                selectedTab = tabPagerState.targetPage,
                palette = activePalette,
                accentColor = animatedAccent,
                glowEnabled = effectiveGlowEnabled,
                glowStrengthPercent = safeGlowPercent,
                onSelectTab = { index ->
                    scope.launch {
                        tabPagerState.animateScrollToPage(index)
                    }
                },
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
            )
        }
    }

    actionTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else Color(0xFF14151C)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = target.tmdb?.title ?: target.fileName,
                    color = UltraTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                MediaActionRow(
                    icon = Icons.Filled.Edit,
                    label = "Rename",
                    tint = UltraTextPrimary
                ) {
                    actionTarget = null
                    renameTarget = target
                }
                MediaActionRow(
                    icon = Icons.Filled.Share,
                    label = "Share",
                    tint = UltraTextPrimary
                ) {
                    actionTarget = null
                    onShareMedia(target)
                }
                MediaActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Delete",
                    tint = Color(0xFFFF5A5F)
                ) {
                    actionTarget = null
                    deleteTarget = target
                }
            }
        }
    }

    renameTarget?.let { target ->
        val stem = remember(target.fileName) { target.fileName.substringBeforeLast('.', target.fileName) }
        var text by remember(target.id) { mutableStateOf(stem) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else Color(0xFF181922),
            title = { Text("Rename file", color = UltraTextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = UltraTextPrimary,
                        unfocusedTextColor = UltraTextPrimary,
                        focusedBorderColor = animatedAccent,
                        unfocusedBorderColor = activePalette.borderTint
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameTarget = null
                        onRenameMedia(target, text)
                    }
                ) {
                    Text("Rename", color = animatedAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = UltraTextMuted)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else Color(0xFF181922),
            title = { Text("Delete video?", color = UltraTextPrimary) },
            text = {
                Text(
                    text = "This will permanently delete \"${target.fileName}\" from your device.",
                    color = UltraTextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        onDeleteMedia(target)
                    }
                ) {
                    Text("Delete", color = Color(0xFFFF5A5F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = UltraTextMuted)
                }
            }
        )
    }
}

private fun formatDurationLabel(durationMs: Long): String {
    if (durationMs <= 0L) return "00:00"
    val totalSec = durationMs / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

@Composable
private fun UltraFoldersTab(
    folders: List<FolderGroup>,
    activeFolder: FolderGroup?,
    accentColor: Color,
    palette: UltraThemePalette,
    onSelectFolder: (FolderGroup) -> Unit,
    onBackFromFolder: () -> Unit,
    onPlayVideo: (MediaItem) -> Unit,
    onVideoMenu: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .build()
    }

    if (activeFolder == null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(
                    title = "Folders",
                    trailingText = "${folders.size} folders"
                )
            }

            if (folders.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No extra local video folders found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UltraTextMuted
                        )
                    }
                }
            } else {
                items(folders, key = { it.key }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(folder) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurface.copy(alpha = 0.72f))
                                .border(0.8.dp, palette.borderTint, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = folder.name,
                                tint = UltraTextMuted,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                color = UltraTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos",
                                color = UltraTextMuted,
                                fontSize = 13.sp
                            )
                        }
                        IconButton(onClick = { onSelectFolder(folder) }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Open folder",
                                tint = UltraTextMuted
                            )
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackFromFolder) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = UltraTextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeFolder.name,
                            color = UltraTextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeFolder.videoCount == 1) "1 video" else "${activeFolder.videoCount} videos",
                            color = UltraTextMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            items(activeFolder.videos, key = { it.id }) { video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayVideo(video) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(126.dp)
                            .height(74.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardSurface)
                            .border(0.6.dp, palette.borderTint, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(video.uriString)
                                .diskCacheKey("thumb_${video.id}")
                                .memoryCacheKey("thumb_${video.id}")
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .crossfade(true)
                                .build(),
                            imageLoader = videoImageLoader,
                            contentDescription = video.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = UltraTextPrimary.copy(alpha = 0.72f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.fileName,
                            color = UltraTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatDurationLabel(video.durationMs),
                            color = UltraTextMuted,
                            fontSize = 12.sp
                        )
                    }

                    IconButton(onClick = { onVideoMenu(video) }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Options",
                            tint = UltraTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(text = label, color = tint, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DynamicHeroBanner(
    entries: List<HeroEntry>,
    pagerState: PagerState,
    accentColor: Color,
    palette: UltraThemePalette,
    glowEnabled: Boolean,
    glowIntensity: Int = 2,
    glowStrengthPercent: Int = glowIntensityToPercent(glowIntensity),
    onPlay: (HeroEntry) -> Unit,
    onInfo: (HeroEntry) -> Unit,
    onRescan: () -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(entries.size) {
        if (entries.size > 1) {
            while (true) {
                delay(10_000L)
                val next = (pagerState.currentPage + 1) % entries.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(
                        durationMillis = 1_200,
                        easing = FastOutSlowInEasing
                    )
                )
            }
        }
    }

    val safePct = glowStrengthPercent.coerceIn(0, 100)
    val heroTintAlpha = interpolateGlowValue(safePct, 0f, 0.20f, 0.32f, 0.44f)
    val bloomAlpha = interpolateGlowValue(safePct, 0f, 0.52f, 0.76f, 0.95f)
    val spreadX = interpolateGlowValue(safePct, 0f, 12f, 15f, 18f)
    val spreadY = interpolateGlowValue(safePct, 0f, 9f, 12f, 15f)
    val eyebrowShadowBlur = interpolateGlowValue(safePct, 0f, 16f, 24f, 32f)
    val borderAlpha = (0.16f + 0.39f * (safePct / 65f)).coerceAtMost(0.62f)
    val onAccentColor = if (accentColor.luminance() > 0.48f) UltraBlack else UltraTextPrimary
    val eyebrowColor = if (glowEnabled) lerp(accentColor, Color.White, 0.28f) else UltraCyan

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(430.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val entry = entries.getOrNull(page) ?: return@HorizontalPager
            Box(modifier = Modifier.fillMaxSize()) {
                val backdropUrl = entry.backdropUrl
                // True offscreen alpha mask fades the actual image pixels into the background glow (no hard seam)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Black,
                                    0.58f to Color.Black,
                                    0.82f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    if (!backdropUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = buildCachedImageRequest(context, backdropUrl, crossfade = false),
                            contentDescription = entry.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.cardSurface)
                        )
                    }

                    if (glowEnabled && heroTintAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to accentColor.copy(alpha = heroTintAlpha * 0.36f),
                                        0.42f to Color.Transparent,
                                        0.78f to accentColor.copy(alpha = heroTintAlpha * 0.55f),
                                        1.0f to Color.Transparent
                                    )
                                )
                        )
                    }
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
                            shadow = if (glowEnabled && eyebrowShadowBlur > 0.5f) {
                                Shadow(
                                    color = accentColor.copy(alpha = 0.95f),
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
                            Box(
                                modifier = Modifier.drawBehind {
                                    if (glowEnabled && bloomAlpha > 0.005f) {
                                        val sx = spreadX.dp.toPx()
                                        val sy = spreadY.dp.toPx()
                                        drawRoundRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    accentColor.copy(alpha = bloomAlpha),
                                                    accentColor.copy(alpha = bloomAlpha * 0.46f),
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
                                color = if (glowEnabled) palette.glassBar else UltraGlass,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (glowEnabled) accentColor.copy(alpha = borderAlpha) else UltraBorder
                                )
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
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
                                                if (active && glowEnabled && bloomAlpha > 0.005f) {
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
                                                    active && glowEnabled -> lerp(accentColor, Color.White, 0.34f)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onRescan,
                shape = CircleShape,
                color = if (glowEnabled) palette.bgTop.copy(alpha = 0.54f) else UltraBlack.copy(alpha = 0.55f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (glowEnabled) accentColor.copy(alpha = borderAlpha) else UltraBorder
                )
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    item: MediaItem,
    surfaceColor: Color = UltraSurface,
    borderColor: Color = UltraBorder,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val posterUrl = resolveArtworkUrl(item.tmdb?.posterPath ?: item.tmdb?.backdropPath, "w500")
    val fraction = item.progress?.progressFraction ?: 0f

    Box(
        modifier = Modifier
            .width(142.dp)
            .aspectRatio(0.58f)
            .clip(RoundedCornerShape(20.dp))
            .background(surfaceColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = buildCachedImageRequest(context, posterUrl, crossfade = false),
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
    surfaceColor: Color = UltraSurface,
    borderColor: Color = UltraBorder,
    onToggleWatched: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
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
        surfaceColor = surfaceColor,
        borderColor = borderColor,
        onToggleWatched = { onToggleWatched(!isWatched) },
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
    )
}

@Composable
private fun SeriesPosterCard(
    group: SeriesGroup,
    showRatings: Boolean,
    surfaceColor: Color = UltraSurface,
    borderColor: Color = UltraBorder,
    onToggleWatched: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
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
        surfaceColor = surfaceColor,
        borderColor = borderColor,
        onToggleWatched = { onToggleWatched(!isWatched) },
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PosterCardFrame(
    title: String,
    year: String?,
    rating: Double?,
    posterUrl: String?,
    isWatched: Boolean,
    progressFraction: Float,
    surfaceColor: Color = UltraSurface,
    borderColor: Color = UltraBorder,
    onToggleWatched: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.57f)
            .clip(cardShape)
            .background(surfaceColor)
            .border(0.8.dp, borderColor, cardShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = buildCachedImageRequest(context, posterUrl, crossfade = false),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = "Tap to Match",
                    tint = UltraTextMuted.copy(alpha = 0.72f),
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Tap to Match",
                    style = MaterialTheme.typography.labelMedium,
                    color = UltraTextMuted.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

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
    palette: UltraThemePalette,
    accentColor: Color,
    glowEnabled: Boolean,
    glowStrengthPercent: Int = 65,
    onSelectTab: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderAlpha = (0.14f + 0.34f * (glowStrengthPercent.coerceIn(0, 100) / 65f)).coerceAtMost(0.56f)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (glowEnabled) palette.glassBar else UltraGlass,
        shadowElevation = 12.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (glowEnabled) accentColor.copy(alpha = borderAlpha) else UltraBorder
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                icon = Icons.Filled.Folder,
                label = "Folders",
                onClick = { onSelectTab(3) }
            )
            BottomNavPill(
                selected = selectedTab == 4,
                icon = Icons.Filled.Search,
                label = "Search",
                onClick = { onSelectTab(4) }
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = UltraTextPrimary,
                    modifier = Modifier.size(20.dp)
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
                horizontal = if (selected) 12.dp else 9.dp,
                vertical = 9.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) UltraBlack else UltraTextPrimary,
                modifier = Modifier.size(19.dp)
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
    palette: UltraThemePalette,
    onOpenMovie: (MediaItem) -> Unit,
    onOpenSeries: (SeriesGroup) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onToggleSeriesWatched: (SeriesGroup, Boolean) -> Unit,
    onLongPressMedia: (MediaItem) -> Unit = {}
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
                    unfocusedBorderColor = palette.borderTint,
                    focusedContainerColor = palette.cardSurface,
                    unfocusedContainerColor = palette.cardSurface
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
                                surfaceColor = palette.cardSurface,
                                borderColor = palette.borderTint,
                                onToggleWatched = { watched -> onToggleSeriesWatched(group, watched) },
                                onClick = { onOpenSeries(group) },
                                onLongClick = { group.episodes.firstOrNull()?.let(onLongPressMedia) },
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
                                surfaceColor = palette.cardSurface,
                                borderColor = palette.borderTint,
                                onToggleWatched = { watched -> onToggleWatched(movie.uriString, watched) },
                                onClick = { onOpenMovie(movie) },
                                onLongClick = { onLongPressMedia(movie) },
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
