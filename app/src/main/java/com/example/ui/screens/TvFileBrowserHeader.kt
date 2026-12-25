package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.NetworkShareConfig
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCard
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import java.io.File

@Composable
fun TvFileBrowserHeaderCard(
    storageDrives: List<StorageDrive>,
    selectedDrive: String,
    isNetworkMode: Boolean,
    isGridView: Boolean,
    sortOption: FileSortOption,
    currentDirectory: File,
    searchQuery: String,
    filterType: String,
    currentConnectedShare: NetworkShareConfig?,
    currentSharePath: String,
    ftpSearchQuery: String,
    onSelectDrive: (StorageDrive) -> Unit,
    onSelectNetworkMode: () -> Unit,
    onSelectSortOption: (FileSortOption) -> Unit,
    onOpenNewFolder: () -> Unit,
    onSelectViewMode: (Boolean) -> Unit,
    onNavigateUpLocal: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilterType: (String) -> Unit,
    onFtpSearchQueryChange: (String) -> Unit,
    onDisconnectShare: () -> Unit,
    onAddShare: () -> Unit,
    onNavigateUpShare: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    val allLabel = stringResource(R.string.file_filter_all)
    val foldersLabel = stringResource(R.string.file_filter_folders)
    val apkLabel = stringResource(R.string.file_filter_apk)
    val videoLabel = stringResource(R.string.file_filter_video)
    val audioLabel = stringResource(R.string.file_filter_audio)
    val imageLabel = stringResource(R.string.file_filter_images)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("files_drive_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(storageDrives, key = { it.path }) { drive ->
                        val isSelected = !isNetworkMode && selectedDrive == drive.path
                        Surface(
                            onClick = { onSelectDrive(drive) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) CyanPrimary else DarkCard,
                            modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    drive.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.Black else TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    drive.name,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            onClick = onSelectNetworkMode,
                            shape = RoundedCornerShape(10.dp),
                            color = if (isNetworkMode) EmeraldTertiary else DarkCard,
                            modifier = Modifier
                                .testTag("network_mode_tab_button")
                                .dpadFocusable(shape = RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Dns,
                                    contentDescription = null,
                                    tint = if (isNetworkMode) Color.Black else EmeraldTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.network_tab_label),
                                    color = if (isNetworkMode) Color.Black else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (!isNetworkMode) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .testTag("files_sort_button")
                                    .background(DarkCard, RoundedCornerShape(8.dp))
                                    .dpadFocusable(shape = RoundedCornerShape(8.dp))
                            ) {
                                Icon(
                                    Icons.Default.Sort,
                                    contentDescription = stringResource(R.string.file_sort_label),
                                    tint = CyanPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = DarkSurface
                            ) {
                                val sortEntries = listOf(
                                    Triple(FileSortOption.NAME_ASC, R.string.file_sort_name_asc, "files_sort_name_asc"),
                                    Triple(FileSortOption.NAME_DESC, R.string.file_sort_name_desc, "files_sort_name_desc"),
                                    Triple(FileSortOption.DATE_DESC, R.string.file_sort_date_desc, "files_sort_date_desc"),
                                    Triple(FileSortOption.SIZE_DESC, R.string.file_sort_size_desc, "files_sort_size_desc")
                                )
                                sortEntries.forEach { (option, labelRes, tag) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes), color = TextPrimary) },
                                        trailingIcon = {
                                            if (sortOption == option) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        modifier = Modifier.testTag(tag),
                                        onClick = {
                                            onSelectSortOption(option)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenNewFolder,
                            modifier = Modifier
                                .testTag("files_new_folder_button")
                                .background(DarkCard, RoundedCornerShape(8.dp))
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Icon(
                                Icons.Default.CreateNewFolder,
                                contentDescription = stringResource(R.string.file_new_folder_btn),
                                tint = EmeraldTertiary
                            )
                        }

                        IconButton(
                            onClick = { onSelectViewMode(false) },
                            modifier = Modifier
                                .background(if (!isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Icon(
                                Icons.Default.ViewList,
                                contentDescription = stringResource(R.string.fb_view_list),
                                tint = if (!isGridView) Color.Black else TextPrimary
                            )
                        }

                        IconButton(
                            onClick = { onSelectViewMode(true) },
                            modifier = Modifier
                                .background(if (isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Icon(
                                Icons.Default.GridView,
                                contentDescription = stringResource(R.string.fb_view_grid),
                                tint = if (isGridView) Color.Black else TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isNetworkMode) {
                val canGoUp = currentDirectory.parentFile != null && currentDirectory.parentFile?.canRead() == true
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onNavigateUpLocal,
                        enabled = canGoUp,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoSecondary, disabledContainerColor = DarkCard),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.file_browser_up_level), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.file_browser_up_level), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = DarkCard,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentDirectory.absolutePath,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.file_search_placeholder), color = TextSecondary, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear), tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPrimary,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                val filters = listOf(
                    "ALL" to allLabel,
                    "FOLDERS" to foldersLabel,
                    "APK" to apkLabel,
                    "VIDEO" to videoLabel,
                    "AUDIO" to audioLabel,
                    "IMAGE" to imageLabel
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    items(filters, key = { it.first }) { (type, label) ->
                        FilterChip(
                            selected = filterType == type,
                            onClick = { onSelectFilterType(type) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary,
                                selectedLabelColor = Color.Black
                            ),
                            modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(8.dp))
                        )
                    }
                }
            } else {
                FtpNetworkHeaderControls(
                    currentConnectedShare = currentConnectedShare,
                    currentSharePath = currentSharePath,
                    searchQuery = ftpSearchQuery,
                    onSearchQueryChange = onFtpSearchQueryChange,
                    onDisconnect = onDisconnectShare,
                    onAddShare = onAddShare,
                    onNavigateUp = onNavigateUpShare
                )
            }
        }
    }
}
