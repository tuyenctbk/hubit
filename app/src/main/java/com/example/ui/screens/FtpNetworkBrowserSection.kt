package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.NetworkFileItem
import com.example.network.NetworkShareConfig
import com.example.network.NetworkTransferState
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCard
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel
import java.util.UUID

@Composable
fun FtpNetworkBrowserContent(
    networkShares: List<NetworkShareConfig>,
    activeShareFiles: List<NetworkFileItem>,
    searchQuery: String,
    isNetworkLoading: Boolean,
    networkTransferState: NetworkTransferState?,
    currentConnectedShare: NetworkShareConfig?,
    viewModel: HubitViewModel,
    onAddShare: () -> Unit,
    onEditShare: (NetworkShareConfig) -> Unit,
    onDeleteShare: (NetworkShareConfig) -> Unit,
    onClearSearch: () -> Unit
) {
    val filteredRemoteFiles = remember(activeShareFiles, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) activeShareFiles
        else activeShareFiles.filter { it.name.contains(q, ignoreCase = true) }
    }

    networkTransferState?.let { transfer ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("network_transfer_progress_card"),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (transfer.isStreaming) {
                            stringResource(R.string.network_buffering_status, transfer.fileName)
                        } else {
                            stringResource(R.string.network_downloading_status, transfer.fileName)
                        },
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (transfer.progressPercent >= 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${transfer.progressPercent}%",
                            color = EmeraldTertiary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (transfer.progressPercent >= 0) {
                    LinearProgressIndicator(
                        progress = { transfer.progressPercent.coerceIn(0, 100) / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldTertiary,
                        trackColor = DarkCard
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldTertiary,
                        trackColor = DarkCard
                    )
                }
            }
        }
    }

    if (currentConnectedShare == null) {
        if (networkShares.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.network_empty_shares), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.network_empty_shares_hint), color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onAddShare,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.network_add_connection), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    Text(
                        stringResource(R.string.network_saved_connections),
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }
                items(networkShares, key = { it.id }) { share ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .dpadFocusable(
                                shape = RoundedCornerShape(14.dp),
                                onClick = { viewModel.connectNetworkShare(share) }
                            ),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldTertiary.copy(alpha = 0.15f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Dns, contentDescription = null, tint = EmeraldTertiary)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(share.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("${share.protocol} • ${share.host}:${share.port}${share.basePath}", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEditShare(share) },
                                    modifier = Modifier.dpadFocusable(shape = CircleShape)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit), tint = CyanPrimary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteShare(share) },
                                    modifier = Modifier.dpadFocusable(shape = CircleShape)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Button(
                                    onClick = { viewModel.connectNetworkShare(share) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.network_connect_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else if (isNetworkLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = CyanPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.network_connecting), color = TextPrimary, fontSize = 13.sp)
            }
        }
    } else if (filteredRemoteFiles.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.FolderOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (activeShareFiles.isNotEmpty() && searchQuery.isNotBlank()) {
                        stringResource(R.string.network_search_empty)
                    } else {
                        stringResource(R.string.network_empty_folder)
                    },
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(filteredRemoteFiles, key = { it.path }) { item ->
                val isMedia = listOf("mp4", "mkv", "avi", "mov", "webm", "ts", "mp3", "m4a", "flac", "wav", "aac", "ogg")
                    .any { item.name.endsWith(".$it", ignoreCase = true) }
                val selectedToast = stringResource(R.string.network_selected_file_toast, item.name)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .dpadFocusable(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                if (item.isDirectory) {
                                    onClearSearch()
                                    viewModel.openShareFolder(item)
                                } else if (isMedia) {
                                    currentConnectedShare.let { config ->
                                        viewModel.streamNetworkMedia(config, item)
                                    }
                                } else {
                                    viewModel.showToast(selectedToast)
                                }
                            }
                        ),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    border = BorderStroke(1.dp, if (isMedia) CyanPrimary.copy(alpha = 0.4f) else DarkBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (item.isDirectory) CyanPrimary.copy(alpha = 0.15f) else if (isMedia) AccentOrange.copy(alpha = 0.15f) else DarkCard,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (item.isDirectory) Icons.Default.Folder else if (isMedia) Icons.Default.Movie else Icons.Default.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) CyanPrimary else if (isMedia) AccentOrange else TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (item.isDirectory) stringResource(R.string.network_folder_label) else formatFileSize(item.size),
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (!item.isDirectory) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { viewModel.downloadNetworkFile(currentConnectedShare, item) },
                                    modifier = Modifier
                                        .testTag("network_download_${item.name}")
                                        .dpadFocusable(shape = CircleShape)
                                ) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = stringResource(R.string.network_download_btn),
                                        tint = EmeraldTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isMedia) {
                                    Button(
                                        onClick = { viewModel.streamNetworkMedia(currentConnectedShare, item) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.hub_iptv_play), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
