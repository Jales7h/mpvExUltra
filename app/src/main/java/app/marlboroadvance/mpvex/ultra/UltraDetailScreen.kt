package app.marlboroadvance.mpvex.ultra

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sin

private val AmoledBlack = Color(0xFF000000)
private val GlassSurface = Color(0xFF14141A).copy(alpha = 0.76f)
private val GlassElevated = Color(0xFF1C1C24).copy(alpha = 0.88f)
private val GlassBorder = Color.White.copy(alpha = 0.16f)
private val AccentCyan = Color(0xFF26D0E8)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextMuted = Color(0xFFD2D4DE)

sealed interface UltraDetailTarget {
    data class Movie(val item: MediaItem) : UltraDetailTarget
    data class Series(val group: SeriesGroup) : UltraDetailTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltraDetailScreen(
    target: UltraDetailTarget,
    adaptiveColorEnabled: Boolean = true,
    accentThemeMode: String = "adaptive",
    glowIntensity: Int = 2,
    glowStrengthPercent: Int = glowIntensityToPercent(glowIntensity),
    initialAccentColor: Color = AccentCyan,
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onToggleWatched: (uriString: String, watched: Boolean) -> Unit,
    onResetProgress: (uriString: String) -> Unit,
    onApplyManualOverride: (overrideKey: String, meta: TmdbMeta) -> Unit,
    onClearManualOverride: (overrideKey: String) -> Unit,
    onOpenInFileExplorer: (MediaItem) -> Unit,
    onRenameMedia: (MediaItem, String) -> Unit = { _, _ -> },
    onShareMedia: (MediaItem) -> Unit = {},
    onDeleteMedia: (MediaItem) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeGlowPercent = glowStrengthPercent.coerceIn(0, 100)
    val effectiveGlowEnabled = adaptiveColorEnabled && safeGlowPercent > 0

    val kind = when (target) {
        is UltraDetailTarget.Movie -> MediaKind.MOVIE
        is UltraDetailTarget.Series -> MediaKind.SERIES_EPISODE
    }
    val initialMeta = when (target) {
        is UltraDetailTarget.Movie -> target.item.tmdb
        is UltraDetailTarget.Series -> target.group.tmdb
    }
    var overrideMeta by remember(target) { mutableStateOf<TmdbMeta?>(null) }
    val tmdbMeta = overrideMeta ?: initialMeta

    val overrideKey = when (target) {
        is UltraDetailTarget.Movie -> "movie:${target.item.uriString}"
        is UltraDetailTarget.Series -> "tv:${target.group.key}"
    }

    val baseTitle = when (target) {
        is UltraDetailTarget.Movie -> tmdbMeta?.title ?: target.item.displayTitle
        is UltraDetailTarget.Series -> tmdbMeta?.title ?: target.group.title
    }

    val allEpisodes = when (target) {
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
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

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
            seasonEpisodes = TmdbClient.fetchSeasonEpisodes(
                tvId = id,
                seasonNumber = selectedSeasonNumber,
                context = context
            )
        } else {
            seasonEpisodes = emptyList()
        }
    }

    LaunchedEffect(seasonEpisodes) {
        if (seasonEpisodes.isNotEmpty()) {
            UltraImagePrefetcher.prefetchSeasonStills(context, seasonEpisodes)
        }
    }

    val visibleEpisodes = remember(allEpisodes, selectedSeasonNumber) {
        val matchingSeason = allEpisodes.filter { it.seasonNumber == selectedSeasonNumber }
        if (matchingSeason.isNotEmpty()) matchingSeason else allEpisodes
    }

    val activePlayItem = when (target) {
        is UltraDetailTarget.Movie -> target.item
        is UltraDetailTarget.Series -> selectedEpisode ?: visibleEpisodes.firstOrNull() ?: allEpisodes.firstOrNull()
    }

    val activeEpisodeMeta = remember(seasonEpisodes, activePlayItem, selectedSeasonNumber) {
        val epNum = activePlayItem?.episodeNumber ?: return@remember null
        val sNum = activePlayItem.seasonNumber ?: selectedSeasonNumber
        seasonEpisodes.firstOrNull { it.seasonNumber == sNum && it.episodeNumber == epNum }
    }

    val cardPosterUrl = resolveArtworkUrl(
        tmdbMeta?.posterPath ?: tmdbMeta?.backdropPath,
        tmdbSize = "w500"
    )

    val heroCandidates = remember(activeEpisodeMeta?.stillPath, tmdbMeta?.backdropPath, cardPosterUrl) {
        buildList {
            resolveArtworkUrl(activeEpisodeMeta?.stillPath, tmdbSize = "w780")?.let { add(it) }
            upgradeToHdBackdrop(tmdbMeta?.backdropPath)?.let { add(it) }
            resolveArtworkUrl(tmdbMeta?.backdropPath, tmdbSize = "w780")?.let { add(it) }
            cardPosterUrl?.let { add(it) }
        }.distinct()
    }
    var heroCandidateIndex by remember(heroCandidates) { mutableIntStateOf(0) }
    val activeHeroUrl = heroCandidates.getOrNull(
        heroCandidateIndex.coerceIn(0, (heroCandidates.size - 1).coerceAtLeast(0))
    )
    var heroImageLoaded by remember(activeHeroUrl) { mutableStateOf(false) }

    val extractFromBanner = adaptiveColorEnabled && accentThemeMode == "adaptive"
    val colorSourceUrl = activeHeroUrl ?: cardPosterUrl
    var extractedAccentColor by remember(target) {
        mutableStateOf(
            colorSourceUrl?.let { HeroColorExtractor.getCached(it) } ?: initialAccentColor
        )
    }

    LaunchedEffect(colorSourceUrl, extractFromBanner) {
        if (!extractFromBanner) return@LaunchedEffect
        val url = colorSourceUrl
        if (url.isNullOrBlank()) {
            extractedAccentColor = AccentCyan
            return@LaunchedEffect
        }
        val cached = HeroColorExtractor.getCached(url)
        if (cached != null) {
            extractedAccentColor = cached
        } else {
            extractedAccentColor = HeroColorExtractor.extractGlowColor(context, url)
        }
    }

    val targetAccent = when {
        !adaptiveColorEnabled -> AccentCyan
        accentThemeMode == "adaptive" -> extractedAccentColor
        else -> resolvePresetAccent(accentThemeMode)
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "detail_accent_color"
    )

    val rawPalette = remember(targetAccent, safeGlowPercent) {
        deriveUltraThemePaletteForPercent(targetAccent, safeGlowPercent)
    }
    val animBgTop by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgTop else AmoledBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "detail_bg_top"
    )
    val animBgMid by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgMid else AmoledBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "detail_bg_mid"
    )
    val animBgBottom by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgBottom else AmoledBlack,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "detail_bg_bottom"
    )
    val animCardSurface by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.cardSurface else GlassElevated,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "detail_card_surface"
    )
    val animGlassBar by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.glassBar else GlassSurface,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "detail_glass_bar"
    )
    val animBorderTint by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.borderTint else GlassBorder,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "detail_border_tint"
    )

    val activePalette = UltraThemePalette(
        bgTop = animBgTop,
        bgMid = animBgMid,
        bgBottom = animBgBottom,
        cardSurface = animCardSurface,
        glassBar = animGlassBar,
        borderTint = animBorderTint
    )

    val infiniteMotion = rememberInfiniteTransition(label = "detail_ambient_motion")
    val driftProgress by infiniteMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "detail_orb_drift"
    )

    val orbAlpha = interpolateGlowValue(safeGlowPercent, 0f, 0.22f, 0.38f, 0.50f)
    val heroTintAlpha = interpolateGlowValue(safeGlowPercent, 0f, 0.20f, 0.32f, 0.44f)
    val bloomAlpha = interpolateGlowValue(safeGlowPercent, 0f, 0.52f, 0.76f, 0.95f)
    val spreadX = interpolateGlowValue(safeGlowPercent, 0f, 12f, 15f, 18f)
    val spreadY = interpolateGlowValue(safeGlowPercent, 0f, 9f, 12f, 15f)
    val eyebrowShadowBlur = interpolateGlowValue(safeGlowPercent, 0f, 16f, 24f, 32f)
    val accentBorderAlpha = (0.16f + 0.39f * (safeGlowPercent / 65f)).coerceAtMost(0.62f)

    val onAccentColor = if (animatedAccent.luminance() > 0.48f) AmoledBlack else TextPrimary
    val eyebrowColor = if (effectiveGlowEnabled) lerp(animatedAccent, Color.White, 0.28f) else AccentCyan
    val accentTextColor = if (effectiveGlowEnabled) lerp(animatedAccent, Color.White, 0.26f) else AccentCyan
    val activeBorder = if (effectiveGlowEnabled) activePalette.borderTint else GlassBorder
    val pillSurface = if (effectiveGlowEnabled) activePalette.cardSurface.copy(alpha = 0.80f) else GlassSurface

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

    val yearText = (activeEpisodeMeta?.airDate ?: details?.releaseDate ?: tmdbMeta?.year)
        ?.take(4)
        ?.takeIf { it.length == 4 }

    val kindLabel = if (target is UltraDetailTarget.Series) "Series" else "Movie"
    val subMetaLine = listOfNotNull(yearText, kindLabel).joinToString("  •  ")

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
                        val wave = sin(driftProgress * Math.PI).toFloat()
                        val orb1Center = Offset(
                            x = size.width * (0.18f + 0.62f * driftProgress),
                            y = size.height * (0.48f + 0.10f * wave)
                        )
                        val orb2Center = Offset(
                            x = size.width * (0.84f - 0.60f * driftProgress),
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
                    drawRect(color = AmoledBlack)
                }
            }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = navBarBottom + 48.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(355.dp)
                        .clipToBounds()
                ) {
                    // Seamless offscreen alpha mask fades image pixels into the page background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Black,
                                        0.56f to Color.Black,
                                        0.82f to Color.Black.copy(alpha = 0.42f),
                                        1.0f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    ) {
                        if (!heroImageLoaded && !cardPosterUrl.isNullOrBlank() && activeHeroUrl != cardPosterUrl) {
                            AsyncImage(
                                model = buildCachedImageRequest(context, cardPosterUrl, crossfade = false),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1.10f)
                                    .alpha(0.68f)
                                    .then(
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            Modifier.blur(20.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }

                        if (!activeHeroUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = buildCachedImageRequest(context, activeHeroUrl, crossfade = true),
                                contentDescription = baseTitle,
                                contentScale = ContentScale.Crop,
                                onSuccess = { heroImageLoaded = true },
                                onError = {
                                    if (heroCandidateIndex < heroCandidates.lastIndex) {
                                        heroCandidateIndex++
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(activePalette.cardSurface)
                            )
                        }

                        if (effectiveGlowEnabled && heroTintAlpha > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to animatedAccent.copy(alpha = heroTintAlpha * 0.36f),
                                            0.42f to Color.Transparent,
                                            0.78f to animatedAccent.copy(alpha = heroTintAlpha * 0.55f),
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
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        val eyebrow = if (target is UltraDetailTarget.Series && activePlayItem != null) {
                            val sNum = activePlayItem.seasonNumber ?: selectedSeasonNumber
                            val eNum = activePlayItem.episodeNumber
                            if (eNum != null) "SEASON $sNum  •  EPISODE $eNum" else "FROM YOUR LIBRARY"
                        } else {
                            "FROM YOUR LIBRARY"
                        }

                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelSmall.copy(
                                shadow = if (effectiveGlowEnabled && eyebrowShadowBlur > 0.5f) {
                                    Shadow(
                                        color = animatedAccent.copy(alpha = 0.95f),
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
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = baseTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subMetaLine.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = subMetaLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(106.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(activePalette.cardSurface)
                            .border(1.dp, activeBorder, RoundedCornerShape(14.dp))
                            .clickable { showSelectDataSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!cardPosterUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = buildCachedImageRequest(context, cardPosterUrl, crossfade = false),
                                contentDescription = baseTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Tap to Match",
                                    tint = accentTextColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "Tap to Match",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val displayHeading = if (target is UltraDetailTarget.Series && activeEpisodeMeta != null) {
                            activeEpisodeMeta.name
                        } else {
                            baseTitle
                        }
                        Text(
                            text = displayHeading,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subMetaLine.isNotBlank()) {
                            Text(
                                text = subMetaLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (runtimeMinutes != null && runtimeMinutes > 0) {
                                MetaPill(
                                    text = "${runtimeMinutes}m",
                                    containerColor = pillSurface,
                                    borderColor = activeBorder
                                )
                            }
                            if (ratingValue != null && ratingValue > 0.0) {
                                MetaPill(
                                    text = String.format(Locale.US, "★ %.1f", ratingValue),
                                    containerColor = pillSurface,
                                    borderColor = activeBorder
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary.copy(alpha = 0.92f),
                        lineHeight = 21.sp,
                        maxLines = if (summaryExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { summaryExpanded = !summaryExpanded }
                    )
                    if (summaryText.length > 150) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (summaryExpanded) "Show less" else "Read more",
                            style = MaterialTheme.typography.labelLarge,
                            color = accentTextColor,
                            modifier = Modifier.clickable { summaryExpanded = !summaryExpanded }
                        )
                    }
                }
            }

            item {
                val resumeMs = activePlayItem?.progress?.takeIf { it.isInProgress }?.positionMs ?: 0L
                val isInProgress = resumeMs > 0L
                val playLabel = if (isInProgress) "Resume" else "Play"

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.drawBehind {
                                if (effectiveGlowEnabled && bloomAlpha > 0.005f) {
                                    val sx = spreadX.dp.toPx()
                                    val sy = spreadY.dp.toPx()
                                    drawRoundRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                animatedAccent.copy(alpha = bloomAlpha),
                                                animatedAccent.copy(alpha = bloomAlpha * 0.46f),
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
                                        color = animatedAccent.copy(alpha = (bloomAlpha * 0.50f).coerceAtMost(0.48f)),
                                        topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                                        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                                        cornerRadius = CornerRadius(size.height, size.height)
                                    )
                                }
                            }
                        ) {
                            Button(
                                onClick = { activePlayItem?.let(onPlayMedia) },
                                enabled = activePlayItem != null,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = animatedAccent,
                                    contentColor = onAccentColor
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = playLabel, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            onClick = {
                                activePlayItem?.let { item ->
                                    onToggleWatched(item.uriString, !isWatched)
                                }
                            },
                            enabled = activePlayItem != null,
                            shape = CircleShape,
                            color = when {
                                isWatched -> animatedAccent.copy(alpha = 0.28f)
                                effectiveGlowEnabled -> activePalette.glassBar
                                else -> GlassElevated
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (effectiveGlowEnabled) {
                                    animatedAccent.copy(alpha = accentBorderAlpha)
                                } else {
                                    GlassBorder
                                }
                            )
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isWatched) Icons.Filled.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = if (isWatched) "Watched" else "Mark watched",
                                    tint = if (isWatched) accentTextColor else TextPrimary
                                )
                            }
                        }
                    }

                    val statusText = when {
                        isWatched -> "Watched"
                        isInProgress -> "Continue watching  •  ${formatDurationShort(resumeMs)}"
                        else -> "Ready to play"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            val genres = details?.genres.orEmpty()
            if (genres.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        items(genres) { genre ->
                            FilterChip(
                                selected = false,
                                onClick = {},
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(genre, color = TextPrimary, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = pillSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = activeBorder
                                )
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
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(seasons, key = { it.seasonNumber }) { season ->
                                val isSelected = season.seasonNumber == selectedSeasonNumber
                                Column(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .clickable { selectedSeasonNumber = season.seasonNumber }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(activePalette.cardSurface)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) animatedAccent else activeBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        val seasonPoster = season.posterPath ?: cardPosterUrl
                                        if (!seasonPoster.isNullOrBlank()) {
                                            AsyncImage(
                                                model = buildCachedImageRequest(context, seasonPoster, crossfade = true),
                                                contentDescription = season.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = season.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) accentTextColor else TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${season.episodeCount} episodes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                if (visibleEpisodes.isNotEmpty()) {
                    item {
                        SectionTitle("Episodes")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(visibleEpisodes, key = { it.id }) { ep ->
                                val epMeta = seasonEpisodes.firstOrNull {
                                    it.episodeNumber == ep.episodeNumber &&
                                        (ep.seasonNumber == null || it.seasonNumber == ep.seasonNumber)
                                }
                                val stillUrl = resolveArtworkUrl(epMeta?.stillPath, tmdbSize = "w780")
                                    ?: activeHeroUrl
                                    ?: cardPosterUrl
                                val isCurrent = ep.id == activePlayItem?.id
                                val epNum = ep.episodeNumber
                                val epLabel = epNum?.let { "$it. " } ?: ""
                                val epTitle = epMeta?.name ?: ep.displayTitle

                                Column(
                                    modifier = Modifier
                                        .width(204.dp)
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
                                            .background(activePalette.cardSurface)
                                            .border(
                                                width = if (isCurrent) 2.dp else 1.dp,
                                                color = if (isCurrent) animatedAccent else activeBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        if (!stillUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = buildCachedImageRequest(context, stillUrl, crossfade = true),
                                                contentDescription = epTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (epNum != null) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (effectiveGlowEnabled) {
                                                    activePalette.bgTop.copy(alpha = 0.78f)
                                                } else {
                                                    AmoledBlack.copy(alpha = 0.72f)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp)
                                            ) {
                                                Text(
                                                    text = "EP $epNum",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isCurrent) accentTextColor else TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = "$epLabel$epTitle",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCurrent) accentTextColor else TextPrimary,
                                        fontWeight = FontWeight.Medium,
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
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(cast, key = { it.id }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(98.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(86.dp)
                                        .clip(CircleShape)
                                        .background(activePalette.cardSurface)
                                        .border(1.dp, activeBorder, CircleShape)
                                ) {
                                    if (!member.profilePath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = buildCachedImageRequest(context, member.profilePath, crossfade = true),
                                            contentDescription = member.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (member.character.isNotBlank()) {
                                    Text(
                                        text = member.character,
                                        style = MaterialTheme.typography.labelSmall,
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
                        CircularProgressIndicator(color = animatedAccent, strokeWidth = 2.dp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = if (effectiveGlowEnabled) {
                    activePalette.bgTop.copy(alpha = 0.62f)
                } else {
                    AmoledBlack.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (effectiveGlowEnabled) {
                        animatedAccent.copy(alpha = accentBorderAlpha)
                    } else {
                        GlassBorder
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box {
                Surface(
                    onClick = { menuExpanded = true },
                    shape = CircleShape,
                    color = if (effectiveGlowEnabled) {
                        activePalette.bgTop.copy(alpha = 0.62f)
                    } else {
                        AmoledBlack.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (effectiveGlowEnabled) {
                            animatedAccent.copy(alpha = accentBorderAlpha)
                        } else {
                            GlassBorder
                        }
                    )
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else GlassElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Select data", color = accentTextColor, fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            menuExpanded = false
                            showSelectDataSheet = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (target is UltraDetailTarget.Series) "Rename folder" else "Rename",
                                color = TextPrimary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            if (activePlayItem != null) showRenameDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            activePlayItem?.let(onShareMedia)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Color(0xFFFF5A5F)) },
                        onClick = {
                            menuExpanded = false
                            if (activePlayItem != null) showDeleteDialog = true
                        }
                    )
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

    if (showRenameDialog && activePlayItem != null) {
        val isSeriesRename = target is UltraDetailTarget.Series
        val initialRenameText = remember(activePlayItem.id, isSeriesRename) {
            if (isSeriesRename) {
                activePlayItem.folderName.takeIf { it.isNotBlank() && it != "Internal Storage" } ?: baseTitle
            } else {
                activePlayItem.fileName.substringBeforeLast('.', activePlayItem.fileName)
            }
        }
        var newName by remember(activePlayItem.id, isSeriesRename) { mutableStateOf(initialRenameText) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else GlassElevated,
            title = {
                Text(
                    text = if (isSeriesRename) "Rename series folder" else "Rename file",
                    color = TextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = animatedAccent,
                        unfocusedBorderColor = activeBorder
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRenameDialog = false
                        onRenameMedia(activePlayItem, newName)
                    }
                ) {
                    Text("Rename", color = accentTextColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    if (showDeleteDialog && activePlayItem != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else GlassElevated,
            title = { Text("Delete video?", color = TextPrimary) },
            text = {
                Text(
                    text = "This will permanently delete \"${activePlayItem.fileName}\" from your device.",
                    color = TextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteMedia(activePlayItem)
                    }
                ) {
                    Text("Delete", color = Color(0xFFFF5A5F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    if (showMoreInfoDialog) {
        AlertDialog(
            onDismissRequest = { showMoreInfoDialog = false },
            containerColor = if (effectiveGlowEnabled) activePalette.cardSurface else GlassElevated,
            title = { Text("More information", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: $baseTitle", color = TextPrimary)
                    activePlayItem?.let { item ->
                        Text("File: ${item.fileName}", color = TextMuted)
                        Text("Size: ${formatBytes(item.sizeBytes)}", color = TextMuted)
                        Text("URI: ${item.uriString}", color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    tmdbMeta?.let { meta ->
                        Text("TMDB ID: ${meta.id}${if (meta.isManualOverride) " (Manual)" else ""}", color = accentTextColor)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreInfoDialog = false }) {
                    Text("Close", color = accentTextColor)
                }
            }
        )
    }

    if (showSelectDataSheet) {
        SelectTmdbDataSheet(
            initialQuery = baseTitle,
            kind = kind,
            hasManualOverride = tmdbMeta?.isManualOverride == true,
            adaptiveColorEnabled = effectiveGlowEnabled,
            accentColor = animatedAccent,
            accentTextColor = accentTextColor,
            onAccentColor = onAccentColor,
            palette = activePalette,
            onDismiss = { showSelectDataSheet = false },
            onSelectCandidate = { candidate ->
                val applied = candidate.copy(isManualOverride = true)
                overrideMeta = applied
                onApplyManualOverride(overrideKey, applied)
                showSelectDataSheet = false
                scope.launch {
                    isLoadingDetails = true
                    details = TmdbClient.fetchDetails(tmdbId = candidate.id, kind = kind)
                    isLoadingDetails = false
                }
            },
            onClearOverride = {
                overrideMeta = null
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
    adaptiveColorEnabled: Boolean,
    accentColor: Color,
    accentTextColor: Color,
    onAccentColor: Color,
    palette: UltraThemePalette,
    onDismiss: () -> Unit,
    onSelectCandidate: (TmdbMeta) -> Unit,
    onClearOverride: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        sheetState = sheetState,
        containerColor = if (adaptiveColorEnabled) palette.bgBottom else Color(0xFF0E0E12)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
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
                        Text("Reset match", color = accentTextColor)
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
                    label = { Text("Search TMDB") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = if (adaptiveColorEnabled) palette.borderTint else GlassBorder,
                        focusedLabelColor = accentTextColor,
                        unfocusedLabelColor = TextMuted
                    )
                )
                Button(
                    onClick = {
                        scope.launch {
                            isSearching = true
                            results = TmdbClient.searchCandidates(query = query, kind = kind, limit = 12)
                            isSearching = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor)
                ) {
                    Text("Find", fontWeight = FontWeight.Bold)
                }
            }

            if (isSearching) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (adaptiveColorEnabled) palette.cardSurface else GlassElevated)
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
                                    .background(if (adaptiveColorEnabled) palette.bgBottom else AmoledBlack)
                            ) {
                                val candidatePoster = candidate.posterPath
                                if (!candidatePoster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = buildCachedImageRequest(context, candidatePoster, crossfade = false),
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
            HorizontalDivider(color = if (adaptiveColorEnabled) palette.borderTint else GlassBorder)
        }
    }
}

private fun upgradeToHdBackdrop(pathOrUrl: String?): String? {
    val resolved = resolveArtworkUrl(pathOrUrl, tmdbSize = "w1280") ?: return null
    return resolved.replace("/t/p/w780/", "/t/p/w1280/")
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp)
    )
}

@Composable
private fun MetaPill(
    text: String,
    containerColor: Color = GlassSurface,
    borderColor: Color = GlassBorder
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
