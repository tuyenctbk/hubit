package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.HubItemEntity
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCard
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable

@Composable
fun MultiThreadDownloadItemCard(
    download: HubItemEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onAction: () -> Unit,
    maxThreads: Int = 4
) {
    val statusColor = when (download.status) {
        "DOWNLOADING" -> CyanPrimary
        "PAUSED" -> AccentOrange
        "COMPLETED" -> EmeraldTertiary
        else -> Color(0xFFEF4444)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(
                shape = RoundedCornerShape(14.dp),
                onClick = {
                    when (download.status) {
                        "COMPLETED" -> onAction()
                        "DOWNLOADING" -> onPause()
                        "PAUSED" -> onResume()
                        "FAILED" -> onRetry()
                    }
                }
            ),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor.copy(alpha = 0.15f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (download.type) {
                                    "APK" -> Icons.Default.Android
                                    "VIDEO" -> Icons.Default.Movie
                                    "AUDIO" -> Icons.Default.PlayArrow
                                    "IMAGE" -> Icons.Default.Image
                                    else -> Icons.Default.FolderZip
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = download.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = download.downloadSpeed.ifEmpty { stringResource(R.string.status_ready) },
                                color = statusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (download.fileSize > 0) {
                                Text(" • ", color = TextSecondary, fontSize = 11.sp)
                                Text(text = formatFileSize(download.fileSize), color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    when (download.status) {
                        "DOWNLOADING" -> {
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .background(AccentOrange.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(3.dp, 12.dp).background(AccentOrange, RoundedCornerShape(1.dp)))
                                    Box(Modifier.size(3.dp, 12.dp).background(AccentOrange, RoundedCornerShape(1.dp)))
                                }
                            }
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .background(Color.Red.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = stringResource(R.string.fetcher_action_cancel), tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            }
                        }
                        "PAUSED" -> {
                            IconButton(
                                onClick = onResume,
                                modifier = Modifier
                                    .background(EmeraldTertiary.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.fetcher_action_resume), tint = EmeraldTertiary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .background(Color.Red.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.fetcher_action_delete), tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            }
                        }
                        "FAILED" -> {
                            IconButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .background(CyanPrimary.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_retry), tint = CyanPrimary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .background(Color.Red.copy(alpha = 0.2f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.fetcher_action_delete), tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            }
                        }
                        "COMPLETED" -> {
                            Button(
                                onClick = onAction,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(8.dp))
                            ) {
                                Icon(
                                    imageVector = if (download.type == "APK") Icons.Default.Android else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (download.type == "APK") stringResource(R.string.fetcher_action_install) else stringResource(R.string.fetcher_action_open),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .background(DarkCard, CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.fetcher_action_delete), tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (download.status == "DOWNLOADING" || download.status == "PAUSED") {
                val isIndeterminate = download.progress < 0
                val normalizeDigits: (String) -> String = { raw ->
                    buildString(raw.length) {
                        raw.forEach { ch ->
                            val digit = Character.digit(ch, 10)
                            if (digit in 0..9) append(('0' + digit)) else append(ch)
                        }
                    }
                }
                val parsedThreads = Regex("•\\s*(\\p{Nd}+)\\b").find(download.downloadSpeed)
                    ?.groupValues?.getOrNull(1)?.let(normalizeDigits)?.toIntOrNull()
                    ?: Regex("(\\p{Nd}+)\\s+threads", RegexOption.IGNORE_CASE).find(download.downloadSpeed)
                        ?.groupValues?.getOrNull(1)?.let(normalizeDigits)?.toIntOrNull()
                val threadBadgeText = when {
                    parsedThreads == 1 || download.downloadSpeed.contains("1 thread", ignoreCase = true) ->
                        stringResource(R.string.fetcher_thread_single)
                    parsedThreads != null && parsedThreads > 1 ->
                        stringResource(R.string.fetcher_threads_active, parsedThreads)
                    else -> stringResource(R.string.fetcher_threads_active, maxThreads)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isIndeterminate -> stringResource(R.string.fetcher_progress_indeterminate)
                            download.status == "PAUSED" -> stringResource(R.string.fetcher_paused_status, download.progress)
                            else -> stringResource(R.string.fetcher_progress_label, download.progress)
                        },
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(text = threadBadgeText, color = CyanPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (isIndeterminate && download.status == "DOWNLOADING") {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = CyanPrimary,
                        trackColor = DarkCard
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { download.progress.coerceIn(0, 100) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = statusColor,
                        trackColor = DarkBorder
                    )
                }
            }
        }
    }
}
