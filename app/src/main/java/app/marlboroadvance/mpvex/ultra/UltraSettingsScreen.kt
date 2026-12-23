package app.marlboroadvance.mpvex.ultra

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.marlboroadvance.mpvex.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

private val SettingsBlack = Color(0xFF000000)
private val SettingsCard = Color(0xFF121318)
private val SettingsBorder = Color.White.copy(alpha = 0.12f)
private val SettingsCyan = Color(0xFF26D0E8)
private val SettingsGreen = Color(0xFF22C55E)
private val SettingsTextPrimary = Color(0xFFFFFFFF)
private val SettingsTextMuted = Color(0xFFC8CAD4)

private const val GITHUB_REPO_URL = "https://github.com/Jalesh7Dh-dev/mpvExUltra"
private const val GITHUB_ISSUES_URL = "https://github.com/Jalesh7Dh-dev/mpvExUltra/issues"
private const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/Jalesh7Dh-dev/mpvExUltra/releases/latest"

private data class UpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val releaseNotes: String,
    val isUpdateAvailable: Boolean
)

@Composable
fun UltraSettingsScreen(
    hideShortClips: Boolean,
    showRatings: Boolean,
    gridColumns: Int,
    adaptiveColorEnabled: Boolean,
    accentThemeMode: String,
    glowIntensity: Int,
    glowStrengthPercent: Int = glowIntensityToPercent(glowIntensity),
    adaptiveAccentColor: Color = SettingsCyan,
    hasStoragePermission: Boolean,
    customFolders: List<String> = emptyList(),
    excludedFolders: List<String> = emptyList(),
    availableFolders: List<String> = emptyList(),
    onBack: () -> Unit,
    onToggleHideShortClips: (Boolean) -> Unit,
    onToggleShowRatings: (Boolean) -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onToggleAdaptiveColor: (Boolean) -> Unit,
    onSelectAccentThemeMode: (String) -> Unit,
    onSelectGlowIntensity: (Int) -> Unit,
    onChangeGlowStrengthPercent: (Int) -> Unit = { pct ->
        onSelectGlowIntensity(
            when {
                pct <= 35 -> 1
                pct <= 72 -> 2
                else -> 3
            }
        )
    },
    onAddCustomFolder: () -> Unit = {},
    onRemoveCustomFolder: (String) -> Unit = {},
    onAddExcludedFolder: () -> Unit = {},
    onExcludeFolderPath: (String) -> Unit = {},
    onRemoveExcludedFolder: (String) -> Unit = {},
    onRescanLibrary: () -> Unit,
    onClearMetadataCache: () -> Unit,
    onClearManualOverrides: () -> Unit,
    onOpenStoragePermissions: () -> Unit,
    onOpenPlayerSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val storageRoot = remember {
        runCatching { Environment.getExternalStorageDirectory().absolutePath.trimEnd('/') }.getOrDefault("")
    }

    var statusNotice by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var showExcludedDialog by remember { mutableStateOf(false) }
    var sliderGlowValue by remember { mutableFloatStateOf(glowStrengthPercent.coerceIn(0, 100).toFloat()) }

    LaunchedEffect(glowStrengthPercent) {
        sliderGlowValue = glowStrengthPercent.coerceIn(0, 100).toFloat()
    }

    val displayedGlowPercent = sliderGlowValue.roundToInt().coerceIn(0, 100)
    val effectiveGlowEnabled = adaptiveColorEnabled && displayedGlowPercent > 0
    val strengthLabel = when {
        displayedGlowPercent == 0 -> "Off"
        displayedGlowPercent <= 35 -> "Soft"
        displayedGlowPercent <= 72 -> "Bright"
        else -> "Ultra"
    }

    val targetAccent = remember(adaptiveColorEnabled, accentThemeMode, adaptiveAccentColor) {
        when {
            !adaptiveColorEnabled -> SettingsCyan
            accentThemeMode == "adaptive" -> adaptiveAccentColor
            else -> resolvePresetAccent(accentThemeMode)
        }
    }
    val activeAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "settings_accent"
    )
    val onActiveAccent = if (activeAccent.luminance() > 0.48f) SettingsBlack else SettingsTextPrimary

    val rawPalette = remember(targetAccent, displayedGlowPercent) {
        deriveUltraThemePaletteForPercent(targetAccent, displayedGlowPercent)
    }
    val bgTop by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgTop else SettingsBlack,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "settings_bg_top"
    )
    val bgMid by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgMid else SettingsBlack,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "settings_bg_mid"
    )
    val bgBottom by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.bgBottom else SettingsBlack,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "settings_bg_bottom"
    )
    val cardBg by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.cardSurface else SettingsCard,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "settings_card_bg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (effectiveGlowEnabled) rawPalette.borderTint else SettingsBorder,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "settings_card_border"
    )

    val motion = rememberInfiniteTransition(label = "settings_orb_motion")
    val drift by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "settings_drift"
    )
    val orbAlpha = interpolateGlowValue(displayedGlowPercent, 0f, 0.22f, 0.38f, 0.50f) * 0.78f

    val versionLabel = remember {
        "v${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                if (effectiveGlowEnabled) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to bgTop,
                            0.46f to bgMid,
                            1.0f to bgBottom
                        )
                    )
                    if (orbAlpha > 0.005f) {
                        val wave = sin(drift * Math.PI).toFloat()
                        val center = Offset(
                            x = size.width * (0.20f + 0.60f * drift),
                            y = size.height * (0.28f + 0.18f * wave)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeAccent.copy(alpha = orbAlpha),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.width * 0.90f
                            ),
                            radius = size.width * 0.90f,
                            center = center
                        )
                    }
                } else {
                    drawRect(color = SettingsBlack)
                }
            }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = if (effectiveGlowEnabled) {
                            lerp(cardBg, activeAccent, 0.10f * (displayedGlowPercent / 65f).coerceAtMost(1f))
                        } else {
                            SettingsCard
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (effectiveGlowEnabled) {
                                activeAccent.copy(
                                    alpha = (0.16f + 0.26f * (displayedGlowPercent / 65f)).coerceAtMost(0.50f)
                                )
                            } else {
                                Color.White.copy(alpha = 0.16f)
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
                                tint = SettingsTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Back",
                                style = MaterialTheme.typography.labelLarge,
                                color = SettingsTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SettingsTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!statusNotice.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SettingsGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SettingsGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusNotice.orEmpty(),
                            color = SettingsTextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            item { SettingsGroupLabel("Library", activeAccent) }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Refresh,
                    title = "Rescan Library",
                    subtitle = "Scan device videos and refresh posters",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        onRescanLibrary()
                        statusNotice = "Library scan started."
                    }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "Add folder manually",
                    subtitle = "Pick a folder if any video is missing from auto-scan",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = onAddCustomFolder
                )
            }

            if (customFolders.isNotEmpty()) {
                items(customFolders, key = { "folder_$it" }) { folderPath ->
                    SettingsFolderChipRow(
                        folderText = formatDisplayFolderPath(folderPath, storageRoot),
                        cardColor = cardBg,
                        borderColor = cardBorder,
                        actionText = "Remove",
                        onAction = {
                            onRemoveCustomFolder(folderPath)
                            statusNotice = "Custom folder removed."
                        }
                    )
                }
            }

            item {
                SettingsActionCard(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Excluded folders",
                    subtitle = if (excludedFolders.isEmpty()) {
                        "Hide unwanted folders from Movies, Series & Folders"
                    } else {
                        "${excludedFolders.size} folder(s) hidden — tap to manage"
                    },
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = { showExcludedDialog = true }
                )
            }

            if (excludedFolders.isNotEmpty()) {
                items(excludedFolders, key = { "excluded_$it" }) { folderPath ->
                    SettingsFolderChipRow(
                        folderText = formatDisplayFolderPath(folderPath, storageRoot),
                        cardColor = cardBg,
                        borderColor = cardBorder,
                        actionText = "Show",
                        onAction = {
                            onRemoveExcludedFolder(folderPath)
                            statusNotice = "Folder restored. Rescanning..."
                        }
                    )
                }
            }

            item {
                SettingsToggleCard(
                    title = "Hide short & camera clips",
                    subtitle = "Ignore WhatsApp, DCIM, and clips under 3 min",
                    checked = hideShortClips,
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onCheckedChange = onToggleHideShortClips
                )
            }

            item { SettingsGroupLabel("Appearance & Glow", activeAccent) }

            item {
                SettingsToggleCard(
                    title = "AMOLED Black mode",
                    subtitle = "Use pure black (#000000) background instead of glow",
                    checked = !adaptiveColorEnabled,
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onCheckedChange = { amoledOn -> onToggleAdaptiveColor(!amoledOn) }
                )
            }

            item {
                SettingsToggleCard(
                    title = "Adaptive color glow",
                    subtitle = "Full-app neon glow synced to the hero banner",
                    checked = adaptiveColorEnabled,
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onCheckedChange = onToggleAdaptiveColor
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (adaptiveColorEnabled) 1f else 0.45f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = "Glow color",
                                color = SettingsTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Auto matches each banner, or pick from 11 neon colors",
                                color = SettingsTextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ultraAccentPresets, key = { it.key }) { preset ->
                                val selected = accentThemeMode == preset.key
                                val dotColor = if (preset.key == "adaptive") adaptiveAccentColor else preset.swatch
                                val chipFill = when {
                                    !selected -> Color.White.copy(alpha = 0.055f)
                                    preset.key == "adaptive" -> adaptiveAccentColor.copy(alpha = 0.22f)
                                    else -> preset.swatch.copy(alpha = 0.22f)
                                }
                                val chipBorderColor = when {
                                    selected && preset.key == "adaptive" -> adaptiveAccentColor.copy(alpha = 0.90f)
                                    selected -> preset.swatch.copy(alpha = 0.92f)
                                    else -> Color.White.copy(alpha = 0.14f)
                                }

                                Surface(
                                    onClick = {
                                        if (adaptiveColorEnabled) {
                                            onSelectAccentThemeMode(preset.key)
                                        }
                                    },
                                    enabled = adaptiveColorEnabled,
                                    shape = CircleShape,
                                    color = chipFill,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = chipBorderColor
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) dotColor.copy(alpha = 0.28f) else Color.Transparent
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (preset.key == "adaptive") {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.linearGradient(
                                                                listOf(
                                                                    Color(0xFF26D0E8),
                                                                    Color(0xFFC04CFF),
                                                                    Color(0xFFFFD426)
                                                                )
                                                            )
                                                        )
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(preset.swatch)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = preset.label,
                                            color = if (selected) SettingsTextPrimary else SettingsTextMuted,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (adaptiveColorEnabled) 1f else 0.45f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Glow strength",
                                    color = SettingsTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Slide left or right — updates every 1% across the app",
                                    color = SettingsTextMuted,
                                    fontSize = 12.sp
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = activeAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.48f))
                            ) {
                                Text(
                                    text = "$displayedGlowPercent% • $strengthLabel",
                                    color = SettingsTextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Slider(
                            value = sliderGlowValue,
                            onValueChange = { value ->
                                sliderGlowValue = value.coerceIn(0f, 100f)
                            },
                            onValueChangeFinished = {
                                onChangeGlowStrengthPercent(sliderGlowValue.roundToInt().coerceIn(0, 100))
                            },
                            enabled = adaptiveColorEnabled,
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (adaptiveColorEnabled) {
                                    lerp(activeAccent, Color.White, 0.25f)
                                } else {
                                    Color.White
                                },
                                activeTrackColor = activeAccent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                                disabledThumbColor = Color.White.copy(alpha = 0.45f),
                                disabledActiveTrackColor = activeAccent.copy(alpha = 0.35f),
                                disabledInactiveTrackColor = Color.White.copy(alpha = 0.08f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(
                                30 to "Soft",
                                65 to "Bright",
                                100 to "Ultra"
                            ).forEach { (presetPct, label) ->
                                val isActiveZone = when (presetPct) {
                                    30 -> displayedGlowPercent in 1..35
                                    65 -> displayedGlowPercent in 36..72
                                    else -> displayedGlowPercent > 72
                                }
                                Text(
                                    text = label,
                                    color = if (isActiveZone) activeAccent else SettingsTextMuted.copy(alpha = 0.72f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isActiveZone) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(enabled = adaptiveColorEnabled) {
                                            sliderGlowValue = presetPct.toFloat()
                                            onChangeGlowStrengthPercent(presetPct)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { SettingsGroupLabel("Display", activeAccent) }

            item {
                SettingsToggleCard(
                    title = "Show ratings on posters",
                    subtitle = "Display TMDB/AniList star score badge",
                    checked = showRatings,
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onCheckedChange = onToggleShowRatings
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Poster grid columns",
                                color = SettingsTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Default is 2 columns",
                                color = SettingsTextMuted,
                                fontSize = 12.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 3).forEach { cols ->
                                val active = gridColumns == cols
                                Surface(
                                    onClick = { onSelectGridColumns(cols) },
                                    shape = CircleShape,
                                    color = if (active) activeAccent else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (active) activeAccent else Color.White.copy(alpha = 0.14f)
                                    )
                                ) {
                                    Text(
                                        text = "$cols",
                                        color = if (active) onActiveAccent else SettingsTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SettingsGroupLabel("Metadata & Cache", activeAccent) }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Clear TMDB & Episode cache",
                    subtitle = "Force fresh poster and episode image scraping",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        onClearMetadataCache()
                        statusNotice = "Metadata cache cleared. Rescanning..."
                    }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Reset manual matches",
                    subtitle = "Remove all custom 'Select data' overrides",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        onClearManualOverrides()
                        statusNotice = "Manual overrides reset."
                    }
                )
            }

            item { SettingsGroupLabel("Storage & Player", activeAccent) }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "Storage access",
                    subtitle = if (hasStoragePermission) "Granted — tap to manage in Android settings" else "Missing — tap to grant permission",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = onOpenStoragePermissions
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Tune,
                    title = "Player Settings",
                    subtitle = "Subtitles, decoder, audio, gestures & controls",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = onOpenPlayerSettings
                )
            }

            item { SettingsGroupLabel("About & Support", activeAccent) }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.SystemUpdate,
                    title = if (isCheckingUpdate) "Checking for updates..." else "Check for Updates",
                    subtitle = "Current: $versionLabel",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        if (!isCheckingUpdate) {
                            isCheckingUpdate = true
                            statusNotice = "Checking GitHub for the latest release..."
                            scope.launch {
                                val result = fetchLatestGithubRelease(BuildConfig.VERSION_NAME)
                                isCheckingUpdate = false
                                if (result == null) {
                                    statusNotice = "Could not check for updates. Check your internet connection."
                                } else if (result.isUpdateAvailable) {
                                    statusNotice = null
                                    updateInfo = result
                                } else {
                                    statusNotice = "You are on the latest version (${result.latestVersion})."
                                }
                            }
                        }
                    }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Star,
                    title = "Star on GitHub",
                    subtitle = "Jalesh7Dh-dev/mpvExUltra — support the project",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = { openExternalUrl(context, GITHUB_REPO_URL) }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.BugReport,
                    title = "Report a Bug / Request Feature",
                    subtitle = "Open GitHub Issues to send feedback",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = { openExternalUrl(context, GITHUB_ISSUES_URL) }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Share,
                    title = "Share mpvExUltra",
                    subtitle = "Send the GitHub link to friends",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Check out mpvExUltra on GitHub: $GITHUB_REPO_URL"
                            )
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Share mpvExUltra"))
                        }
                    }
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Info,
                    title = "Version & Build Info",
                    subtitle = "$versionLabel — tap to copy",
                    accentColor = activeAccent,
                    cardColor = cardBg,
                    borderColor = cardBorder,
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("mpvExUltra version", versionLabel))
                        statusNotice = "Copied: $versionLabel"
                    }
                )
            }
        }
    }

    if (showExcludedDialog) {
        val mergedFolders = remember(availableFolders, excludedFolders, storageRoot) {
            val map = LinkedHashMap<String, String>()
            (excludedFolders + availableFolders).forEach { raw ->
                val display = formatDisplayFolderPath(raw, storageRoot)
                val key = display.lowercase(Locale.ROOT)
                if (key.isNotBlank() && !map.containsKey(key)) {
                    map[key] = raw
                }
            }
            map.entries
                .sortedBy { it.key }
                .map { it.value }
        }

        AlertDialog(
            onDismissRequest = { showExcludedDialog = false },
            containerColor = if (effectiveGlowEnabled) cardBg else Color(0xFF14151B),
            title = {
                Text(
                    text = "Excluded folders",
                    color = SettingsTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Checked folders will be hidden from your entire library.",
                        color = SettingsTextMuted,
                        fontSize = 12.sp
                    )

                    if (mergedFolders.isEmpty()) {
                        Text(
                            text = "No folders detected yet. Tap 'Browse storage' to select a folder to hide.",
                            color = SettingsTextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(mergedFolders, key = { "dlg_$it" }) { folderPath ->
                                val displayPath = formatDisplayFolderPath(folderPath, storageRoot)
                                val matchedExcluded = excludedFolders.firstOrNull {
                                    formatDisplayFolderPath(it, storageRoot).equals(displayPath, ignoreCase = true)
                                }
                                val isExcluded = matchedExcluded != null
                                val folderName = displayPath.substringAfterLast('/').ifBlank { displayPath }

                                Surface(
                                    onClick = {
                                        if (matchedExcluded != null) {
                                            onRemoveExcludedFolder(matchedExcluded)
                                        } else {
                                            onExcludeFolderPath(folderPath)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isExcluded) {
                                        activeAccent.copy(alpha = 0.14f)
                                    } else {
                                        Color.White.copy(alpha = 0.05f)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isExcluded) {
                                            activeAccent.copy(alpha = 0.55f)
                                        } else {
                                            Color.White.copy(alpha = 0.10f)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isExcluded,
                                            onCheckedChange = null,
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = activeAccent,
                                                checkmarkColor = onActiveAccent,
                                                uncheckedColor = SettingsTextMuted
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folderName,
                                                color = SettingsTextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = displayPath,
                                                color = SettingsTextMuted,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }
            },
            confirmButton = {
                TextButton(onClick = { showExcludedDialog = false }) {
                    Text("Done", color = activeAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExcludedDialog = false
                        onAddExcludedFolder()
                    }
                ) {
                    Text("Browse storage", color = SettingsTextPrimary)
                }
            }
        )
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            containerColor = if (effectiveGlowEnabled) cardBg else Color(0xFF14151B),
            title = {
                Text(
                    text = "Update available (${info.latestVersion})",
                    color = SettingsTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = info.releaseNotes.ifBlank { "A newer version of mpvExUltra is available on GitHub." },
                    color = SettingsTextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        updateInfo = null
                        openExternalUrl(context, info.releaseUrl)
                    }
                ) {
                    Text("Download", color = activeAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { updateInfo = null }) {
                    Text("Later", color = SettingsTextMuted)
                }
            }
        )
    }
}

private fun formatDisplayFolderPath(rawPath: String, storageRootAbs: String): String {
    val cleanRoot = storageRootAbs.replace('\\', '/').trimEnd('/')
    var path = rawPath.trim().replace('\\', '/')
    if (cleanRoot.isNotBlank() && path.startsWith(cleanRoot, ignoreCase = true)) {
        path = path.substring(cleanRoot.length)
    }
    return path.trim('/').ifBlank { rawPath.trim() }
}

private suspend fun fetchLatestGithubRelease(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
    runCatching {
        val url = URL(GITHUB_LATEST_RELEASE_API)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "mpvExUltra-Updater")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val htmlUrl = json.optString("html_url", GITHUB_REPO_URL).ifBlank { GITHUB_REPO_URL }
            val notes = json.optString("body", "").take(500).trim()
            if (tag.isBlank()) return@runCatching null
            val isNewer = isRemoteVersionNewer(currentVersion, tag)
            UpdateInfo(
                latestVersion = tag,
                releaseUrl = htmlUrl,
                releaseNotes = notes,
                isUpdateAvailable = isNewer
            )
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

private fun isRemoteVersionNewer(current: String, remote: String): Boolean {
    val curParts = current.trim().removePrefix("v").removePrefix("V")
        .substringBefore('-')
        .split('.')
        .map { it.toIntOrNull() ?: 0 }
    val remParts = remote.trim().removePrefix("v").removePrefix("V")
        .substringBefore('-')
        .split('.')
        .map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(curParts.size, remParts.size)
    for (i in 0 until maxLen) {
        val c = curParts.getOrElse(i) { 0 }
        val r = remParts.getOrElse(i) { 0 }
        if (r > c) return true
        if (r < c) return false
    }
    return false
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

@Composable
private fun SettingsGroupLabel(text: String, accentColor: Color = SettingsCyan) {
    Text(
        text = text.uppercase(),
        color = accentColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingsFolderChipRow(
    folderText: String,
    cardColor: Color,
    borderColor: Color,
    actionText: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = folderText,
                color = SettingsTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            )
            Surface(
                onClick = onAction,
                shape = CircleShape,
                color = Color(0xFFFF5A5F).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(0xFFFF5A5F).copy(alpha = 0.42f))
            ) {
                Text(
                    text = actionText,
                    color = Color(0xFFFF7A7E),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color = SettingsCyan,
    cardColor: Color = SettingsCard,
    borderColor: Color = SettingsBorder,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = title,
                    color = SettingsTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = SettingsTextMuted,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (accentColor.luminance() > 0.48f) SettingsBlack else SettingsTextPrimary,
                    checkedTrackColor = accentColor,
                    checkedBorderColor = accentColor,
                    uncheckedThumbColor = Color(0xFFD8DAE2),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                    uncheckedBorderColor = Color.White.copy(alpha = 0.24f)
                )
            )
        }
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color = SettingsCyan,
    cardColor: Color = SettingsCard,
    borderColor: Color = SettingsBorder,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = SettingsTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = SettingsTextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}
