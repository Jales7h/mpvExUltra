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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SettingsBlack = Color(0xFF000000)
private val SettingsCard = Color(0xFF121318)
private val SettingsBorder = Color.White.copy(alpha = 0.12f)
private val SettingsCyan = Color(0xFF26D0E8)
private val SettingsGreen = Color(0xFF22C55E)
private val SettingsTextPrimary = Color(0xFFFFFFFF)
private val SettingsTextMuted = Color(0xFFC8CAD4)

@Composable
fun UltraSettingsScreen(
    hideShortClips: Boolean,
    showRatings: Boolean,
    gridColumns: Int,
    hasStoragePermission: Boolean,
    onBack: () -> Unit,
    onToggleHideShortClips: (Boolean) -> Unit,
    onToggleShowRatings: (Boolean) -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onRescanLibrary: () -> Unit,
    onClearMetadataCache: () -> Unit,
    onClearManualOverrides: () -> Unit,
    onOpenStoragePermissions: () -> Unit,
    onOpenMpvexApp: () -> Unit
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var statusNotice by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBlack)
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
                        color = SettingsCard,
                        modifier = Modifier.border(1.dp, SettingsBorder, CircleShape)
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

            item { SettingsGroupLabel("Library") }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Refresh,
                    title = "Rescan Library",
                    subtitle = "Scan device videos and refresh posters",
                    onClick = {
                        onRescanLibrary()
                        statusNotice = "Library scan started."
                    }
                )
            }

            item {
                SettingsToggleCard(
                    title = "Hide short & camera clips",
                    subtitle = "Ignore WhatsApp, DCIM, and clips under 3 min",
                    checked = hideShortClips,
                    onCheckedChange = onToggleHideShortClips
                )
            }

            item { SettingsGroupLabel("Display") }

            item {
                SettingsToggleCard(
                    title = "Show ratings on posters",
                    subtitle = "Display TMDB/AniList star score badge",
                    checked = showRatings,
                    onCheckedChange = onToggleShowRatings
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SettingsCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SettingsBorder, RoundedCornerShape(18.dp))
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
                                    color = if (active) SettingsCyan else Color(0xFF1E2028)
                                ) {
                                    Text(
                                        text = "$cols",
                                        color = if (active) SettingsBlack else SettingsTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SettingsGroupLabel("Metadata & Cache") }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Clear TMDB & Episode cache",
                    subtitle = "Force fresh poster and episode image scraping",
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
                    onClick = {
                        onClearManualOverrides()
                        statusNotice = "Manual overrides reset."
                    }
                )
            }

            item { SettingsGroupLabel("Storage & Player") }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "Storage access",
                    subtitle = if (hasStoragePermission) "Granted — tap to manage in Android settings" else "Missing — tap to grant permission",
                    onClick = onOpenStoragePermissions
                )
            }

            item {
                SettingsActionCard(
                    icon = Icons.Filled.Tune,
                    title = "mpvEx Player & File Browser",
                    subtitle = "Open mpvEx for subtitle, decoder & gesture settings",
                    onClick = onOpenMpvexApp
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = SettingsCyan,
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
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SettingsCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SettingsBorder, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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
                    checkedThumbColor = SettingsBlack,
                    checkedTrackColor = SettingsCyan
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
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SettingsCard,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, SettingsBorder, RoundedCornerShape(18.dp))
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
                    .background(SettingsCyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SettingsCyan,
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
