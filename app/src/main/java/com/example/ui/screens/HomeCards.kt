package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.HubItemEntity
import com.example.data.model.SystemMemoryInfo
import com.example.optimizer.OptimizationProgress
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable

@Composable
fun HomeBridgeHeroCard(
    isServerRunning: Boolean,
    pulseAlpha: Float,
    pinEnabled: Boolean,
    webDashboardUrl: String,
    onRefreshNetwork: () -> Unit,
    onOpenBridgeTab: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, CyanPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0284C7).copy(alpha = 0.3f))
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (isServerRunning) EmeraldTertiary.copy(alpha = pulseAlpha * 0.4f) else Color.Red.copy(alpha = 0.2f),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(10.dp)
                                    .background(
                                        color = if (isServerRunning) EmeraldTertiary.copy(alpha = pulseAlpha) else Color.Red,
                                        shape = CircleShape
                                    )
                            )
                        }
                        Text(
                            text = if (isServerRunning) stringResource(R.string.bridge_status_running) else stringResource(R.string.bridge_status_stopped),
                            color = if (isServerRunning) EmeraldTertiary else Color.Red,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pinEnabled) {
                            Surface(
                                color = EmeraldTertiary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.bridge_pin_badge),
                                    color = EmeraldTertiary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(
                            onClick = onRefreshNetwork,
                            modifier = Modifier.dpadFocusable(shape = CircleShape)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_refresh), tint = TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = stringResource(R.string.bridge_hero_desc), color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    val isNarrow = maxWidth < 360.dp
                    if (maxWidth < 500.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = webDashboardUrl,
                                color = CyanPrimary,
                                fontSize = if (isNarrow) 17.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Button(
                                onClick = onOpenBridgeTab,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_open_qr_button")
                                    .dpadFocusable()
                            ) {
                                Icon(Icons.Default.QrCode, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.bridge_btn_open), color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = webDashboardUrl,
                                color = CyanPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = onOpenBridgeTab,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                                modifier = Modifier
                                    .testTag("home_open_qr_button")
                                    .dpadFocusable()
                            ) {
                                Icon(Icons.Default.QrCode, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.bridge_btn_open), color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PinnedIptvFavoritesSection(
    favorites: List<HubItemEntity>,
    onPlayChannel: (HubItemEntity) -> Unit,
    onOpenAllChannels: () -> Unit
) {
    Column(modifier = Modifier.testTag("home_iptv_favorites_section")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_iptv_favorites_title),
                    color = AccentOrange,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            OutlinedButton(
                onClick = onOpenAllChannels,
                modifier = Modifier
                    .testTag("home_open_iptv_btn")
                    .dpadFocusable()
            ) {
                Text(stringResource(R.string.home_iptv_all_channels), color = AccentOrange, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(favorites, key = { it.id }) { channel ->
                Card(
                    onClick = { onPlayChannel(channel) },
                    modifier = Modifier
                        .width(210.dp)
                        .testTag("home_fav_channel_${channel.id}")
                        .dpadFocusable(shape = RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AccentOrange.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AccentOrange.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.title,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.hub_iptv_play),
                                color = AccentOrange,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeActiveDownloadsSection(
    activeDownloads: List<HubItemEntity>,
    onOpenFetcher: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.fetcher_active_tasks_title, activeDownloads.size),
                color = AccentOrange,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            OutlinedButton(
                onClick = onOpenFetcher,
                modifier = Modifier.dpadFocusable()
            ) {
                Text(stringResource(R.string.quick_action_fetcher), color = AccentOrange, fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        activeDownloads.forEach { download ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(download.title, color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(download.downloadSpeed, color = CyanPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (download.progress < 0) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = CyanPrimary,
                            trackColor = DarkBorder
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { download.progress.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = CyanPrimary,
                            trackColor = DarkBorder
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeSystemHealthSection(
    memoryInfo: SystemMemoryInfo?,
    onBoostRam: () -> Unit,
    onCleanCache: () -> Unit
) {
    val placeholder = stringResource(R.string.optimizer_scanning_placeholder)
    val ramDisplayText = memoryInfo?.let { "${it.usedRamMb}MB / ${it.totalRamMb}MB" } ?: placeholder
    val ramProgress = (memoryInfo?.ramUsagePercent ?: 0) / 100f
    val ramBarColor = if ((memoryInfo?.ramUsagePercent ?: 0) > 80) Color(0xFFEF4444) else CyanPrimary
    val ramPctLabel = memoryInfo?.let { stringResource(R.string.home_ram_usage_pct, it.ramUsagePercent) }
    val storageDisplayText = memoryInfo?.let { "${it.usedStorageGb}GB / ${it.totalStorageGb}GB" } ?: placeholder
    val storageProgress = (memoryInfo?.storageUsagePercent ?: 0) / 100f
    val storagePctLabel = memoryInfo?.let { stringResource(R.string.home_storage_usage_pct, it.storageUsagePercent) }

    Column {
        Text(
            text = stringResource(R.string.system_status_title),
            color = CyanPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 500.dp) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeHealthCard(
                        title = stringResource(R.string.system_ram_label),
                        displayText = ramDisplayText,
                        pctLabel = ramPctLabel,
                        progress = ramProgress,
                        barColor = ramBarColor,
                        buttonColor = IndigoSecondary,
                        buttonLabel = stringResource(R.string.optimizer_btn_boost),
                        icon = Icons.Default.Speed,
                        buttonIcon = Icons.Default.RocketLaunch,
                        buttonTag = "home_boost_ram_button",
                        onClick = onBoostRam
                    )
                    HomeHealthCard(
                        title = stringResource(R.string.system_storage_label),
                        displayText = storageDisplayText,
                        pctLabel = storagePctLabel,
                        progress = storageProgress,
                        barColor = EmeraldTertiary,
                        buttonColor = EmeraldTertiary,
                        buttonLabel = stringResource(R.string.optimizer_btn_clean_cache),
                        icon = Icons.Default.CleaningServices,
                        buttonIcon = Icons.Default.CleaningServices,
                        buttonTag = "home_clean_cache_button",
                        onClick = onCleanCache
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HomeHealthCard(
                        modifier = Modifier.weight(1f),
                        title = stringResource(R.string.system_ram_label),
                        displayText = ramDisplayText,
                        pctLabel = ramPctLabel,
                        progress = ramProgress,
                        barColor = ramBarColor,
                        buttonColor = IndigoSecondary,
                        buttonLabel = stringResource(R.string.optimizer_btn_boost),
                        icon = Icons.Default.Speed,
                        buttonIcon = Icons.Default.RocketLaunch,
                        buttonTag = "home_boost_ram_button",
                        onClick = onBoostRam
                    )
                    HomeHealthCard(
                        modifier = Modifier.weight(1f),
                        title = stringResource(R.string.system_storage_label),
                        displayText = storageDisplayText,
                        pctLabel = storagePctLabel,
                        progress = storageProgress,
                        barColor = EmeraldTertiary,
                        buttonColor = EmeraldTertiary,
                        buttonLabel = stringResource(R.string.optimizer_btn_clean_cache),
                        icon = Icons.Default.CleaningServices,
                        buttonIcon = Icons.Default.CleaningServices,
                        buttonTag = "home_clean_cache_button",
                        onClick = onCleanCache
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHealthCard(
    title: String,
    displayText: String,
    pctLabel: String?,
    progress: Float,
    barColor: Color,
    buttonColor: Color,
    buttonLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    buttonIcon: androidx.compose.ui.graphics.vector.ImageVector,
    buttonTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = barColor)
                Text(title, color = TextSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(displayText, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (pctLabel != null) {
                Text(pctLabel, color = TextSecondary, fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = barColor,
                trackColor = DarkBorder
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                modifier = Modifier.fillMaxWidth().testTag(buttonTag).dpadFocusable()
            ) {
                Icon(buttonIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(buttonLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
