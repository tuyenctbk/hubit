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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel
import java.io.File

@Composable
fun SmartLibrarySubScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current
    val allItems by viewModel.allHubItems.collectAsState()
    val audioQueue by viewModel.audioQueue.collectAsState()
    val audioQueueIndex by viewModel.audioQueueIndex.collectAsState()

    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDeleteItem by remember { mutableStateOf<HubItemEntity?>(null) }
    var previewImageItem by remember { mutableStateOf<HubItemEntity?>(null) }

    val completedItems = remember(allItems) {
        allItems.filter { it.status == "COMPLETED" && it.type != "IPTV" }
    }

    val filteredItems = remember(completedItems, selectedFilter, searchQuery) {
        val byType = when (selectedFilter) {
            "APK" -> completedItems.filter { it.type == "APK" }
            "VIDEO" -> completedItems.filter { it.type == "VIDEO" }
            "AUDIO" -> completedItems.filter { it.type == "AUDIO" }
            "IMAGE" -> completedItems.filter { it.type == "IMAGE" }
            else -> completedItems
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) byType
        else byType.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.receivedSource.contains(q, ignoreCase = true)
        }
    }

    val audioItemsInView = remember(filteredItems, completedItems) {
        filteredItems.filter { it.type == "AUDIO" }.ifEmpty { completedItems.filter { it.type == "AUDIO" } }
    }

    val startAudioItem: (HubItemEntity) -> Unit = { item ->
        val idx = audioItemsInView.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            viewModel.playAudioQueue(audioItemsInView, idx)
        } else {
            viewModel.playVideo(item.title, item.pathOrUrl)
        }
    }

    val openItem: (HubItemEntity) -> Unit = { item ->
        when (item.type) {
            "VIDEO", "IPTV" -> viewModel.playVideo(item.title, item.pathOrUrl)
            "AUDIO" -> startAudioItem(item)
            "APK" -> viewModel.installApkFile(item.pathOrUrl)
            "IMAGE" -> previewImageItem = item
            else -> viewModel.showToast(context.getString(R.string.fetcher_file_saved_toast, item.pathOrUrl))
        }
    }

    pendingDeleteItem?.let { item ->
        ConfirmDeleteItemDialog(
            itemTitle = item.title,
            isLocalFile = !isRemoteMediaPath(item.pathOrUrl),
            onConfirm = {
                viewModel.deleteHubItem(item.id, deleteLocalFile = true)
                pendingDeleteItem = null
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    previewImageItem?.let { item ->
        ImageViewerDialog(
            title = item.title,
            pathOrUrl = item.pathOrUrl,
            onDismiss = { previewImageItem = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.hub_search_placeholder), fontSize = 13.sp, color = TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPrimary,
                unfocusedBorderColor = DarkBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .testTag("hub_library_search_input")
        )

        val allFilterText = stringResource(R.string.hub_filter_all, completedItems.size)
        val videoFilterText = stringResource(R.string.hub_filter_video)
        val apkFilterText = stringResource(R.string.hub_filter_apk)
        val audioFilterText = stringResource(R.string.hub_filter_audio)
        val imageFilterText = stringResource(R.string.hub_filter_images)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            item {
                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text(allFilterText) },
                    modifier = Modifier.testTag("hub_filter_all_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = Color.Black)
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "VIDEO",
                    onClick = { selectedFilter = "VIDEO" },
                    label = { Text(videoFilterText) },
                    modifier = Modifier.testTag("hub_filter_video_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentOrange, selectedLabelColor = Color.White)
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "APK",
                    onClick = { selectedFilter = "APK" },
                    label = { Text(apkFilterText) },
                    modifier = Modifier.testTag("hub_filter_apk_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldTertiary, selectedLabelColor = Color.White)
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "AUDIO",
                    onClick = { selectedFilter = "AUDIO" },
                    label = { Text(audioFilterText) },
                    modifier = Modifier.testTag("hub_filter_audio_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = IndigoSecondary, selectedLabelColor = Color.White)
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "IMAGE",
                    onClick = { selectedFilter = "IMAGE" },
                    label = { Text(imageFilterText) },
                    modifier = Modifier.testTag("hub_filter_image_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanPrimary, selectedLabelColor = Color.Black)
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (filteredItems.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(R.string.hub_empty_library), color = TextSecondary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(stringResource(R.string.hub_empty_library_hint), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    items(filteredItems, key = { it.id }) { item ->
                        val isLocal = !isRemoteMediaPath(item.pathOrUrl)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .dpadFocusable(shape = RoundedCornerShape(12.dp), onClick = { openItem(item) }),
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when (item.type) {
                                            "APK" -> EmeraldTertiary.copy(alpha = 0.2f)
                                            "VIDEO" -> AccentOrange.copy(alpha = 0.2f)
                                            "AUDIO" -> IndigoSecondary.copy(alpha = 0.2f)
                                            "IMAGE" -> CyanPrimary.copy(alpha = 0.2f)
                                            else -> IndigoSecondary.copy(alpha = 0.2f)
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when (item.type) {
                                                    "APK" -> Icons.Default.Android
                                                    "VIDEO" -> Icons.Default.Movie
                                                    "AUDIO" -> Icons.Default.MusicNote
                                                    "IMAGE" -> Icons.Default.Image
                                                    else -> Icons.Default.Folder
                                                },
                                                contentDescription = null,
                                                tint = when (item.type) {
                                                    "APK" -> EmeraldTertiary
                                                    "VIDEO" -> AccentOrange
                                                    "AUDIO" -> IndigoSecondary
                                                    "IMAGE" -> CyanPrimary
                                                    else -> IndigoSecondary
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = item.title,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.receivedSource} • ${formatFileSize(item.fileSize)}",
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    when (item.type) {
                                        "VIDEO" -> {
                                            Button(
                                                onClick = { viewModel.playVideo(item.title, item.pathOrUrl) },
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(stringResource(R.string.hub_play_exo), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        "AUDIO" -> {
                                            Button(
                                                onClick = { startAudioItem(item) },
                                                colors = ButtonDefaults.buttonColors(containerColor = IndigoSecondary),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.testTag("hub_play_audio_${item.id}")
                                            ) {
                                                Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(stringResource(R.string.hub_play_audio), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        "IMAGE" -> {
                                            Button(
                                                onClick = { previewImageItem = item },
                                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(stringResource(R.string.hub_view_image), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        "APK" -> {
                                            Button(
                                                onClick = { viewModel.installApkFile(item.pathOrUrl) },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(stringResource(R.string.hub_install_apk), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    if (isLocal) {
                                        IconButton(
                                            onClick = { shareLocalFile(context, File(item.pathOrUrl), viewModel) },
                                            modifier = Modifier.testTag("hub_share_item_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Share,
                                                contentDescription = stringResource(R.string.file_action_share),
                                                tint = CyanPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { pendingDeleteItem = item },
                                        modifier = Modifier.testTag("hub_delete_item_${item.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (audioQueue.isNotEmpty() && audioQueueIndex in audioQueue.indices) {
            AudioMiniPlayerBar(
                queue = audioQueue,
                currentIndex = audioQueueIndex,
                onPrevious = { viewModel.previousAudioTrack() },
                onNext = { viewModel.nextAudioTrack() },
                onClose = { viewModel.stopAudioQueue() }
            )
        }
    }
}
