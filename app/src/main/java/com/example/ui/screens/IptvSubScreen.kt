package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun IptvLiveTvSubScreen(viewModel: HubitViewModel) {
    val allItems by viewModel.allHubItems.collectAsState()
    val favoriteUrls by viewModel.favoriteChannelUrls.collectAsState()
    val iptvItems = remember(allItems) { allItems.filter { it.type == "IPTV" } }

    val allGroupLabel = stringResource(R.string.hub_iptv_group_all)
    val defaultGroupLabel = stringResource(R.string.hub_iptv_group_default)
    val allToken = "__ALL__"
    val favoritesToken = "__FAVORITES__"

    var m3uUrlInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(allToken) }
    var pendingDeleteChannel by remember { mutableStateOf<HubItemEntity?>(null) }
    var showChannelFormDialog by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<HubItemEntity?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val m3uFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importIptvPlaylistFromUri(it) }
    }

    val m3uExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        uri?.let { viewModel.exportIptvPlaylistToUri(it) }
    }

    val favoriteCount = remember(iptvItems, favoriteUrls) {
        iptvItems.count { it.pathOrUrl in favoriteUrls }
    }

    val groupCounts = remember(iptvItems, defaultGroupLabel) {
        val counts = linkedMapOf<String, Int>()
        iptvItems.forEach { item ->
            val parts = item.receivedSource.split("|")
            val group = if (parts.size >= 2 && parts[1].isNotBlank()) parts[1] else defaultGroupLabel
            counts[group] = (counts[group] ?: 0) + 1
        }
        counts
    }

    LaunchedEffect(groupCounts, selectedGroup) {
        if (selectedGroup != allToken && selectedGroup != favoritesToken && selectedGroup !in groupCounts.keys) {
            selectedGroup = allToken
        }
    }

    val filteredChannels = remember(iptvItems, selectedGroup, groupCounts, favoriteUrls, searchQuery, defaultGroupLabel) {
        val byGroup = when {
            selectedGroup == favoritesToken -> iptvItems.filter { it.pathOrUrl in favoriteUrls }
            selectedGroup == allToken || selectedGroup !in groupCounts.keys -> iptvItems
            else -> iptvItems.filter { item ->
                val parts = item.receivedSource.split("|")
                val group = if (parts.size >= 2 && parts[1].isNotBlank()) parts[1] else defaultGroupLabel
                group == selectedGroup
            }
        }
        val q = searchQuery.trim()
        val bySearch = if (q.isEmpty()) byGroup else byGroup.filter {
            val parts = it.receivedSource.split("|")
            val group = if (parts.size >= 2 && parts[1].isNotBlank()) parts[1] else defaultGroupLabel
            it.title.contains(q, ignoreCase = true) ||
                group.contains(q, ignoreCase = true)
        }
        bySearch.sortedByDescending { it.pathOrUrl in favoriteUrls }
    }

    pendingDeleteChannel?.let { channel ->
        ConfirmDeleteItemDialog(
            itemTitle = channel.title,
            isLocalFile = false,
            onConfirm = {
                viewModel.deleteHubItem(channel.id, deleteLocalFile = false)
                pendingDeleteChannel = null
            },
            onDismiss = { pendingDeleteChannel = null }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(16.dp),
            title = { Text(stringResource(R.string.hub_iptv_clear_title), color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.hub_iptv_clear_msg, iptvItems.size), color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearIptvChannels()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text(stringResource(R.string.action_delete), color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextPrimary)
                }
            }
        )
    }

    if (showChannelFormDialog) {
        IptvChannelFormDialog(
            initial = editingChannel,
            onSave = { name, url, group ->
                val target = editingChannel
                if (target == null) {
                    viewModel.addIptvChannel(name, url, group)
                } else {
                    viewModel.updateIptvChannel(target.id, name, url, group)
                }
                showChannelFormDialog = false
                editingChannel = null
            },
            onDismiss = {
                showChannelFormDialog = false
                editingChannel = null
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.hub_iptv_title), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Text(stringResource(R.string.hub_iptv_channels_count, iptvItems.size), color = CyanPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = m3uUrlInput,
                        onValueChange = { m3uUrlInput = it },
                        placeholder = { Text(stringResource(R.string.hub_iptv_url_placeholder), fontSize = 12.sp, color = TextSecondary) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_iptv_url_input"),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPrimary,
                            unfocusedBorderColor = DarkBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Button(
                        onClick = {
                            val trimmed = m3uUrlInput.trim()
                            if (trimmed.isBlank()) {
                                viewModel.showToast(defaultGroupLabel.let { "" }.ifEmpty { "Enter an M3U playlist URL" })
                            } else {
                                viewModel.importIptvPlaylist(trimmed)
                                m3uUrlInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("hub_iptv_load_btn")
                    ) {
                        Icon(Icons.Default.AddLink, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.hub_iptv_btn_load), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                m3uFilePickerLauncher.launch(
                                    arrayOf(
                                        "audio/x-mpegurl",
                                        "application/vnd.apple.mpegurl",
                                        "application/x-mpegurl",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .testTag("hub_iptv_import_file_btn")
                                .dpadFocusable(shape = RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.hub_iptv_import_file_btn), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = {
                                editingChannel = null
                                showChannelFormDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .testTag("hub_iptv_add_channel_btn")
                                .dpadFocusable(shape = RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.hub_iptv_add_channel_btn), color = AccentOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    if (iptvItems.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { m3uExportLauncher.launch("hubit_iptv_playlist.m3u") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .testTag("hub_iptv_export_btn")
                                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.hub_iptv_export_btn), color = EmeraldTertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { showClearAllDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .testTag("hub_iptv_clear_btn")
                                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.hub_iptv_clear_btn), color = Color(0xFFEF4444), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        if (iptvItems.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.hub_iptv_search_placeholder), fontSize = 13.sp, color = TextSecondary) },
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
                    .testTag("hub_iptv_search_input")
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                item(key = "chip_favorites") {
                    FilterChip(
                        selected = selectedGroup == favoritesToken,
                        onClick = { selectedGroup = favoritesToken },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (selectedGroup == favoritesToken) Color.Black else AccentOrange,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.hub_iptv_favorites_chip, favoriteCount), fontSize = 12.sp) },
                        modifier = Modifier.testTag("hub_iptv_favorites_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentOrange,
                            selectedLabelColor = Color.Black,
                            labelColor = TextSecondary
                        )
                    )
                }
                item(key = "chip_all") {
                    FilterChip(
                        selected = selectedGroup == allToken,
                        onClick = { selectedGroup = allToken },
                        label = { Text(stringResource(R.string.hub_iptv_group_chip_count, allGroupLabel, iptvItems.size), fontSize = 12.sp) },
                        modifier = Modifier.testTag("hub_iptv_all_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanPrimary,
                            selectedLabelColor = Color.Black,
                            labelColor = TextSecondary
                        )
                    )
                }
                items(groupCounts.entries.toList(), key = { "group_${it.key}" }) { (group, count) ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        label = { Text(stringResource(R.string.hub_iptv_group_chip_count, group, count), fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanPrimary,
                            selectedLabelColor = Color.Black,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        if (filteredChannels.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.hub_iptv_no_channels), color = TextSecondary, fontSize = 14.sp)
                        Text(stringResource(R.string.hub_iptv_no_channels_hint), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 270.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredChannels, key = { it.id }) { channel ->
                    val parts = channel.receivedSource.split("|")
                    val groupName = if (parts.size >= 2 && parts[1].isNotBlank()) parts[1] else defaultGroupLabel
                    val isFavorite = channel.pathOrUrl in favoriteUrls

                    IptvChannelCard(
                        channel = channel,
                        groupName = groupName,
                        isFavorite = isFavorite,
                        onPlay = { viewModel.playVideo(channel.title, channel.pathOrUrl) },
                        onToggleFavorite = { viewModel.toggleFavoriteChannel(channel.pathOrUrl) },
                        onEdit = {
                            editingChannel = channel
                            showChannelFormDialog = true
                        },
                        onDelete = { pendingDeleteChannel = channel }
                    )
                }
            }
        }
    }
}
