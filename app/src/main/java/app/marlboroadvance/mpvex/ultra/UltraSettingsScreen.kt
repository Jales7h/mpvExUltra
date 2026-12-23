package app.marlboroadvance.mpvex.ultra

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.marlboroadvance.mpvex.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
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
    adaptiveAccentColor: Color = SettingsCyan,
    hasStoragePermission: Boolean,
    customFolders: List<String> = emptyList(),
    onBack: () -> Unit,
    onToggleHideShortClips: (Boolean) -> Unit,
    onToggleShowRatings: (Boolean) -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onToggleAdaptiveColor: (Boolean) -> Unit,
    onSelectAccentThemeMode: (String) -> Unit,
    onSelectGlowIntensity: (Int) -> Unit,
    onAddCustomFolder: () -> Unit = {},
    onRemoveCustomFolder: (String) -> Unit = {},
    onRescanLibrary: () -> Unit,
    onClearMetadataCache: () -> Unit,
    onClearManualOverrides: () -> Unit,
    onOpenStoragePermissions: () -> Unit,
    onOpenPlayerSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

    val targetAccent = remember(adaptiveColorEnabled, accentThemeMode, adaptiveAccentColor) {
        when {
            !adaptiveColorEnabled -> SettingsCyan
            accentThemeMode == "adaptive" -> adaptiveAccentColor
            else -> resolvePresetAccent(accentThemeMode)
        }
    }
    val activeAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "settings_accent"
    )
    val onActiveAccent = if (activeAccent.luminance() > 0.48f) SettingsBlack else SettingsTextPrimary

    val rawPalette = remember(targetAccent, glowIntensity) {
        deriveUltraThemePalette(targetAccent, glowIntensity)
    }
    val bgTop by animateColorAsState(
        targetValue = if (adaptiveColorEnabled) rawPalette.bgTop else SettingsBlack,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "settings_bg_top"
    )
    val bgMid by animateColorAsState(
        targetValue = if (adaptiveColorEnabled) rawPalette.bgMid else SettingsBlack,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "settings_bg_mid"
    )
    val bgBottom by animateColorAsState(
        targetValue = if (adaptiveColorEnabled) rawPalette.bgBottom else SettingsBlack,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "settings_bg_bottom"
    )
    val cardBg by animateColorAsState(
        targetValue = if (adaptiveColorEnabled) rawPalette.cardSurface else SettingsCard,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "settings_card_bg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (adaptiveColorEnabled) rawPalette.borderTint else SettingsBorder,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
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
    val orbAlpha = when (glowIntensity.coerceIn(1, 3)) {
        1 -> 0.14f
        3 -> 0.34f
        else -> 0.24f
    }

    val versionLabel = remember {
        "v${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                if (adaptiveColorEnabled) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to bgTop,
                            0.46f to bgMid,
                            1.0f to bgBottom
                        )
                    )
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
                        color = cardBg,
                        modifier = Modifier.border(1.dp, cardBorder, CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SettingsGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = folderPath,
                                color = SettingsTextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "Remove",
                                color = Color(0xFFFF5A5F),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRemoveCustomFolder(folderPath) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (adaptiveColorEnabled) 1f else 0.45f)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(ultraAccentPresets, key = { it.key }) { preset ->
                                val selected = accentThemeMode == preset.key
                                val pillBg = if (selected) preset.swatch else Color(0xFF1E2028)
                                val pillText = if (selected && preset.swatch.luminance() > 0.48f) {
                                    SettingsBlack
                                } else {
                                    SettingsTextPrimary
                                }

                                Surface(
                                    onClick = {
                                        if (adaptiveColorEnabled) {
                                            onSelectAccentThemeMode(preset.key)
                                        }
                                    },
                                    enabled = adaptiveColorEnabled,
                                    shape = RoundedCornerShape(999.dp),
                                    color = pillBg,
                                    modifier = Modifier.border(
                                        width = 1.dp,
                                        color = if (selected) preset.swatch else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (preset.key == "adaptive") {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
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
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) pillText.copy(alpha = 0.85f)
                                                        else preset.swatch
                                                    )
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = preset.label,
                                            color = pillText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (adaptiveColorEnabled) 1f else 0.45f)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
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
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = "Glow strength",
                                color = SettingsTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Bright is recommended for balance",
                                color = SettingsTextMuted,
                                fontSize = 12.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                1 to "Soft",
                                2 to "Bright",
                                3 to "Ultra"
                            ).forEach { (level, label) ->
                                val active = glowIntensity == level
                                Surface(
                                    onClick = {
                                        if (adaptiveColorEnabled) {
                                            onSelectGlowIntensity(level)
                                        }
                                    },
                                    enabled = adaptiveColorEnabled,
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) activeAccent else Color(0xFF1E2028)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) onActiveAccent else SettingsTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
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
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) activeAccent else Color(0xFF1E2028)
                                ) {
                                    Text(
                                        text = "$cols",
                                        color = if (active) onActiveAccent else SettingsTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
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
                    onClick = {
                        openExternalUrl(context, GITHUB_REPO_URL)
                    }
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
                    onClick = {
                        openExternalUrl(context, GITHUB_ISSUES_URL)
                    }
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

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            containerColor = cardBg,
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
        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
    )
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
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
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
                    checkedTrackColor = accentColor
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
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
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
