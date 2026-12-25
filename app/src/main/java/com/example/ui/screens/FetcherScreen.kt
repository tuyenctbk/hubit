package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun FetcherScreen(viewModel: HubitViewModel) {
    val subTab by viewModel.fetcherSubTab.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { viewModel.setFetcherSubTab(0) },
                shape = RoundedCornerShape(10.dp),
                color = if (subTab == 0) CyanPrimary else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("fetcher_tab_downloader")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.RocketLaunch,
                        contentDescription = null,
                        tint = if (subTab == 0) Color.Black else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.fetcher_tab_downloader),
                        color = if (subTab == 0) Color.Black else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = { viewModel.setFetcherSubTab(1) },
                shape = RoundedCornerShape(10.dp),
                color = if (subTab == 1) CyanPrimary else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("fetcher_tab_browser")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Language,
                        contentDescription = null,
                        tint = if (subTab == 1) Color.Black else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.fetcher_tab_browser),
                        color = if (subTab == 1) Color.Black else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (subTab == 0) {
            DownloaderSubScreen(viewModel)
        } else {
            BrowserSubScreen(viewModel)
        }
    }
}

@Composable
fun DownloaderSubScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var inputUrl by remember { mutableStateOf("") }
    var pendingDeleteDownload by remember { mutableStateOf<HubItemEntity?>(null) }
    var previewImageDownload by remember { mutableStateOf<HubItemEntity?>(null) }
    val allItems by viewModel.allHubItems.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()

    val downloads = allItems.filter {
        it.receivedSource.startsWith("DOWNLOADER") || it.status == "DOWNLOADING"
    }
    val hasFinished = downloads.any { it.status == "COMPLETED" || it.status == "FAILED" }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = CyanPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.fetcher_title_download),
                            color = CyanPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputUrl,
                            onValueChange = { inputUrl = it },
                            placeholder = { Text(stringResource(R.string.fetcher_url_placeholder), color = TextSecondary) },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val clipText = clipboardManager.getText()?.text?.trim().orEmpty()
                                        if (clipText.isNotEmpty()) {
                                            inputUrl = clipText
                                        } else {
                                            viewModel.showToast(context.getString(R.string.fetcher_clipboard_empty_toast))
                                        }
                                    },
                                    modifier = Modifier.testTag("downloader_paste_button")
                                ) {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = stringResource(R.string.fetcher_paste_url_cd),
                                        tint = CyanPrimary
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("downloader_url_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPrimary,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Button(
                            onClick = {
                                val trimmed = inputUrl.trim()
                                if (trimmed.startsWith("http://", ignoreCase = true) ||
                                    trimmed.startsWith("https://", ignoreCase = true)
                                ) {
                                    viewModel.downloadUrl(trimmed)
                                    inputUrl = ""
                                } else {
                                    viewModel.showToast(context.getString(R.string.fetcher_invalid_url_toast))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("downloader_start_button")
                                .dpadFocusable(shape = RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.fetcher_btn_download), color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.fetcher_active_tasks_title, downloads.size),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                if (hasFinished) {
                    OutlinedButton(
                        onClick = { viewModel.clearFinishedDownloads() },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .testTag("downloader_clear_finished_btn")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.fetcher_clear_finished),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (downloads.isEmpty()) {
            item {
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
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(stringResource(R.string.fetcher_no_tasks), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(stringResource(R.string.fetcher_no_tasks_hint), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(downloads, key = { it.id }) { download ->
                val savedMsg = stringResource(R.string.fetcher_file_saved_toast, download.pathOrUrl)
                MultiThreadDownloadItemCard(
                    download = download,
                    onPause = { viewModel.pauseDownload(download.id) },
                    onResume = { viewModel.resumeDownload(download.id) },
                    onRetry = { viewModel.retryDownload(download.id) },
                    onCancel = {
                        if (download.status == "DOWNLOADING") {
                            viewModel.cancelDownload(download.id)
                        } else {
                            pendingDeleteDownload = download
                        }
                    },
                    onAction = {
                        when (download.type) {
                            "APK" -> viewModel.installApkFile(download.pathOrUrl)
                            "VIDEO", "AUDIO" -> viewModel.playVideo(download.title, download.pathOrUrl)
                            "IMAGE" -> previewImageDownload = download
                            else -> viewModel.showToast(savedMsg)
                        }
                    },
                    maxThreads = appSettings.maxDownloadThreads
                )
            }
        }
    }

    previewImageDownload?.let { target ->
        ImageViewerDialog(
            title = target.title,
            pathOrUrl = target.pathOrUrl,
            onDismiss = { previewImageDownload = null }
        )
    }

    pendingDeleteDownload?.let { target ->
        ConfirmDeleteItemDialog(
            itemTitle = target.title,
            isLocalFile = false,
            onConfirm = {
                if (target.status == "DOWNLOADING" || target.status == "PAUSED") {
                    viewModel.cancelDownload(target.id)
                } else {
                    viewModel.deleteHubItem(target.id, deleteLocalFile = false)
                }
                pendingDeleteDownload = null
            },
            onDismiss = { pendingDeleteDownload = null }
        )
    }
}
