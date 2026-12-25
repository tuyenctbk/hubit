package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.HubItemEntity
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
fun RecentItemContextCard(
    item: HubItemEntity,
    onPlayVideo: (String, String) -> Unit,
    onInstallApk: (String) -> Unit,
    onDownloadLink: (String) -> Unit,
    onViewImage: (HubItemEntity) -> Unit = {},
    onOpenHub: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_recent_item_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val accent = when (item.type) {
                "APK" -> EmeraldTertiary
                "VIDEO", "IPTV" -> AccentOrange
                "AUDIO" -> IndigoSecondary
                else -> CyanPrimary
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.2f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (item.type) {
                            "APK" -> Icons.Default.Android
                            "VIDEO", "IPTV" -> Icons.Default.Movie
                            "AUDIO" -> Icons.Default.MusicNote
                            "IMAGE" -> Icons.Default.Image
                            "LINK" -> Icons.Default.Download
                            else -> Icons.Default.FolderZip
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.bridge_source_prefix, item.receivedSource) + " • " + formatFileSize(item.fileSize),
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))

            when (item.type) {
                "APK" -> Button(
                    onClick = { onInstallApk(item.pathOrUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.fetcher_action_install), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                "VIDEO", "IPTV" -> Button(
                    onClick = { onPlayVideo(item.title, item.pathOrUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.hub_iptv_play), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                "AUDIO" -> Button(
                    onClick = { onPlayVideo(item.title, item.pathOrUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoSecondary),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.hub_play_audio), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                "IMAGE" -> Button(
                    onClick = { onViewImage(item) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.hub_view_image), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                "LINK" -> Button(
                    onClick = { onDownloadLink(item.pathOrUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.fetcher_btn_download), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                else -> OutlinedButton(onClick = onOpenHub, modifier = Modifier.dpadFocusable()) {
                    Text(stringResource(R.string.fetcher_action_open), color = TextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}

@Composable
fun BackgroundOptimizationProgressCard(
    progress: OptimizationProgress,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(shape = RoundedCornerShape(16.dp), onClick = onDismiss),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (progress.isCompleted) EmeraldTertiary.copy(alpha = 0.15f) else DarkSurface
        ),
        border = BorderStroke(1.5.dp, if (progress.isCompleted) EmeraldTertiary else CyanPrimary)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (progress.isCompleted) EmeraldTertiary else CyanPrimary,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (progress.isCompleted) Icons.Default.CheckCircle else Icons.Default.Speed,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (progress.isCompleted) stringResource(R.string.opt_banner_completed) else stringResource(R.string.opt_banner_running),
                            color = if (progress.isCompleted) EmeraldTertiary else CyanPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Text(text = progress.stage, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (progress.isCompleted) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(stringResource(R.string.opt_banner_dismiss), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
            if (progress.isRunning) {
                Spacer(modifier = Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress.progressPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = CyanPrimary,
                    trackColor = DarkBorder
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.opt_progress_label, progress.progressPercent), color = TextSecondary, fontSize = 11.sp)
                    Text(stringResource(R.string.opt_freed_cache, progress.freedCacheMb), color = CyanPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
