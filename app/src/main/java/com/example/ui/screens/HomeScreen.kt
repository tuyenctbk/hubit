package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.HubItemEntity
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun HomeScreen(
    viewModel: HubitViewModel,
    onNavigateTab: (Int) -> Unit
) {
    val localIp by viewModel.localIpAddress.collectAsState()
    val isLanConnected by viewModel.isLanConnected.collectAsState()
    val isServerRunning by viewModel.isServerRunning.collectAsState()
    val allItems by viewModel.allHubItems.collectAsState()
    val favoriteUrls by viewModel.favoriteChannelUrls.collectAsState()
    val activeDownloads by viewModel.activeDownloads.collectAsState()
    val memoryInfo by viewModel.systemMemoryInfo.collectAsState()
    val optProgress by viewModel.optimizationProgress.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    val hasValidLanIp = isLanConnected && localIp.isNotBlank()
    val webDashboardUrl = if (hasValidLanIp) {
        viewModel.getBridgeDashboardUrl(localIp, settings)
    } else {
        stringResource(R.string.bridge_offline_ip_placeholder)
    }
    var previewImageItem by remember { mutableStateOf<HubItemEntity?>(null) }

    val pinnedFavorites = remember(allItems, favoriteUrls) {
        allItems.filter { it.type == "IPTV" && it.pathOrUrl in favoriteUrls }
    }
    val recentFeedItems = remember(allItems) {
        allItems.filter { it.type != "IPTV" && it.status == "COMPLETED" }.take(5)
    }

    previewImageItem?.let { item ->
        ImageViewerDialog(
            title = item.title,
            pathOrUrl = item.pathOrUrl,
            onDismiss = { previewImageItem = null }
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "serverStatusPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_lazy_column")
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (optProgress.isRunning || optProgress.isCompleted) {
            item {
                BackgroundOptimizationProgressCard(
                    progress = optProgress,
                    onDismiss = { viewModel.dismissOptimizationProgress() }
                )
            }
        }

        item {
            HomeBridgeHeroCard(
                isServerRunning = isServerRunning && hasValidLanIp,
                pulseAlpha = pulseAlpha,
                pinEnabled = settings.bridgePinEnabled && settings.bridgePin.length == 4,
                webDashboardUrl = webDashboardUrl,
                onRefreshNetwork = { viewModel.refreshNetworkInfo() },
                onOpenBridgeTab = { onNavigateTab(1) }
            )
        }

        if (pinnedFavorites.isNotEmpty()) {
            item {
                PinnedIptvFavoritesSection(
                    favorites = pinnedFavorites,
                    onPlayChannel = { channel -> viewModel.playVideo(channel.title, channel.pathOrUrl) },
                    onOpenAllChannels = { viewModel.openHubSubTab(1) }
                )
            }
        }

        if (activeDownloads.isNotEmpty()) {
            item {
                HomeActiveDownloadsSection(
                    activeDownloads = activeDownloads,
                    onOpenFetcher = { onNavigateTab(2) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_recent_feed_title),
                    color = CyanPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                if (recentFeedItems.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { viewModel.openHubSubTab(0) },
                        modifier = Modifier
                            .testTag("home_see_all_hub_btn")
                            .dpadFocusable()
                    ) {
                        Text(stringResource(R.string.home_see_all), color = CyanPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (recentFeedItems.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.hub_empty_library), color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.hub_empty_library_hint), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(recentFeedItems, key = { it.id }) { item ->
                RecentItemContextCard(
                    item = item,
                    onPlayVideo = { title, path -> viewModel.playVideo(title, path) },
                    onInstallApk = { path -> viewModel.installApkFile(path) },
                    onDownloadLink = { url -> viewModel.downloadUrl(url) },
                    onViewImage = { target -> previewImageItem = target },
                    onOpenHub = { viewModel.openHubSubTab(0) }
                )
            }
        }

        item {
            HomeSystemHealthSection(
                memoryInfo = memoryInfo,
                onBoostRam = { viewModel.boostRam() },
                onCleanCache = { viewModel.cleanCache() }
            )
        }
    }
}
