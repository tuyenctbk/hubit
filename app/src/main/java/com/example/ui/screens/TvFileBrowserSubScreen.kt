package com.example.ui.screens

import android.content.Context
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel
import com.example.network.NetworkShareConfig
import com.example.network.NetworkFileItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

data class StorageDrive(
    val name: String,
    val path: String,
    val icon: ImageVector,
    val isRemovable: Boolean
)

data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

@Composable
fun TvFileBrowserSubScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current

    val networkShares by viewModel.networkShares.collectAsState()
    val activeShareFiles by viewModel.activeShareFiles.collectAsState()
    val isNetworkLoading by viewModel.isNetworkLoading.collectAsState()
    val currentConnectedShare by viewModel.currentConnectedShare.collectAsState()

    var isNetworkMode by remember { mutableStateOf(false) }

    // Available storage roots (Internal, USB, App Downloads)
    val storageDrives = remember { detectStorageDrives(context) }
    var selectedDrive by remember { mutableStateOf(storageDrives.firstOrNull()?.path ?: "") }
    var currentDirectory by remember {
        mutableStateOf(
            File(selectedDrive.ifEmpty { context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.absolutePath ?: "/storage/emulated/0" })
        )
    }

    var isGridView by remember { mutableStateOf(true) }
    var filterType by remember { mutableStateOf("ALL") } // ALL, APK, VIDEO, AUDIO, FOLDERS
    var searchQuery by remember { mutableStateOf("") }

    // Read files in current directory
    val fileList = remember(currentDirectory, filterType, searchQuery) {
        try {
            val files = currentDirectory.listFiles()?.toList() ?: emptyList()
            files.map { f ->
                FileItem(
                    file = f,
                    name = f.name,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModified = f.lastModified(),
                    extension = f.extension.lowercase()
                )
            }.filter { item ->
                val matchesSearch = searchQuery.isBlank() || item.name.contains(searchQuery, ignoreCase = true)
                val matchesFilter = when (filterType) {
                    "FOLDERS" -> item.isDirectory
                    "APK" -> item.extension == "apk"
                    "VIDEO" -> listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension)
                    "AUDIO" -> listOf("mp3", "m4a", "flac", "wav", "aac").contains(item.extension)
                    else -> true
                }
                matchesSearch && matchesFilter
            }.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        } catch (e: Exception) {
            emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Storage drive selector & view mode toolbar
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isCompact = maxWidth < 550.dp
                    if (isCompact) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(storageDrives) { drive ->
                                    val isSelected = !isNetworkMode && selectedDrive == drive.path
                                    Surface(
                                        onClick = {
                                            isNetworkMode = false
                                            selectedDrive = drive.path
                                            currentDirectory = File(drive.path)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) CyanPrimary else DarkCard,
                                        modifier = Modifier.dpadFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = {
                                                isNetworkMode = false
                                                selectedDrive = drive.path
                                                currentDirectory = File(drive.path)
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                drive.icon,
                                                contentDescription = null,
                                                tint = if (isSelected) Color.Black else TextPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                drive.name,
                                                color = if (isSelected) Color.Black else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                item {
                                    Surface(
                                        onClick = { isNetworkMode = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isNetworkMode) EmeraldTertiary else DarkCard,
                                        modifier = Modifier.dpadFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = { isNetworkMode = true }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Dns,
                                                contentDescription = null,
                                                tint = if (isNetworkMode) Color.Black else EmeraldTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                "SMB / FTP",
                                                color = if (isNetworkMode) Color.Black else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { isGridView = false },
                                    modifier = Modifier
                                        .background(if (!isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                        .dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = { isGridView = false })
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ViewList,
                                        contentDescription = stringResource(R.string.fb_view_list),
                                        tint = if (!isGridView) Color.Black else TextPrimary
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                IconButton(
                                    onClick = { isGridView = true },
                                    modifier = Modifier
                                        .background(if (isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                        .dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = { isGridView = true })
                                ) {
                                    Icon(
                                        Icons.Default.GridView,
                                        contentDescription = stringResource(R.string.fb_view_grid),
                                        tint = if (isGridView) Color.Black else TextPrimary
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f, fill = false),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(storageDrives) { drive ->
                                    val isSelected = !isNetworkMode && selectedDrive == drive.path
                                    Surface(
                                        onClick = {
                                            isNetworkMode = false
                                            selectedDrive = drive.path
                                            currentDirectory = File(drive.path)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) CyanPrimary else DarkCard,
                                        modifier = Modifier.dpadFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = {
                                                isNetworkMode = false
                                                selectedDrive = drive.path
                                                currentDirectory = File(drive.path)
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                drive.icon,
                                                contentDescription = null,
                                                tint = if (isSelected) Color.Black else TextPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                drive.name,
                                                color = if (isSelected) Color.Black else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                item {
                                    Surface(
                                        onClick = { isNetworkMode = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isNetworkMode) EmeraldTertiary else DarkCard,
                                        modifier = Modifier.dpadFocusable(
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = { isNetworkMode = true }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Dns,
                                                contentDescription = null,
                                                tint = if (isNetworkMode) Color.Black else EmeraldTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                "SMB / FTP",
                                                color = if (isNetworkMode) Color.Black else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = { isGridView = false },
                                    modifier = Modifier
                                        .background(if (!isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                        .dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = { isGridView = false })
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ViewList,
                                        contentDescription = stringResource(R.string.fb_view_list),
                                        tint = if (!isGridView) Color.Black else TextPrimary
                                    )
                                }

                                IconButton(
                                    onClick = { isGridView = true },
                                    modifier = Modifier
                                        .background(if (isGridView) CyanPrimary else DarkCard, RoundedCornerShape(8.dp))
                                        .dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = { isGridView = true })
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
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isNetworkMode) {
                    // Breadcrumb navigation & Parent Directory button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canGoUp = currentDirectory.parentFile != null && currentDirectory.parentFile?.canRead() == true
                        Button(
                            onClick = {
                                currentDirectory.parentFile?.let { parent ->
                                    if (parent.canRead()) currentDirectory = parent
                                }
                            },
                            enabled = canGoUp,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IndigoSecondary,
                                disabledContainerColor = DarkCard
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.dpadFocusable(
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    currentDirectory.parentFile?.let { parent ->
                                        if (parent.canRead()) currentDirectory = parent
                                    }
                                }
                            )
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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

                    // Filter chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            "ALL" to stringResource(R.string.file_filter_all),
                            "FOLDERS" to stringResource(R.string.file_filter_folders),
                            "APK" to stringResource(R.string.file_filter_apk),
                            "VIDEO" to stringResource(R.string.file_filter_video),
                            "AUDIO" to stringResource(R.string.file_filter_audio)
                        ).forEach { (type, label) ->
                            FilterChip(
                                selected = filterType == type,
                                onClick = { filterType = type },
                                label = { Text(label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanPrimary,
                                    selectedLabelColor = Color.Black
                                ),
                                modifier = Modifier.dpadFocusable(
                                    shape = RoundedCornerShape(8.dp),
                                    onClick = { filterType = type }
                                )
                            )
                        }
                    }
                } else {
                    // Network Share Connected Header & Share Switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lan, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (currentConnectedShare != null) "Đang kết nối: ${currentConnectedShare?.name} (${currentConnectedShare?.host})" else "Chọn máy chủ trong mạng LAN để duyệt và phát trực tuyến",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        if (currentConnectedShare != null) {
                            Button(
                                onClick = { viewModel.disconnectNetworkShare() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = { viewModel.disconnectNetworkShare() })
                            ) {
                                Text(stringResource(R.string.network_disconnect), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isNetworkMode) {
            // Network Browser UI
            if (currentConnectedShare == null) {
                // Show list of available shares to connect
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = EmeraldTertiary.copy(alpha = 0.15f),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Dns, contentDescription = null, tint = EmeraldTertiary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column {
                                        Text(share.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text("${share.protocol} • ${share.host}:${share.port}${share.basePath}", color = TextSecondary, fontSize = 11.sp)
                                    }
                                }

                                Button(
                                    onClick = { viewModel.connectNetworkShare(share) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp), onClick = { viewModel.connectNetworkShare(share) })
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.network_connect_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                // Connected share file viewer
                if (isNetworkLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = CyanPrimary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(stringResource(R.string.network_connecting), color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                } else if (activeShareFiles.isEmpty()) {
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
                            Text(stringResource(R.string.network_empty_folder), color = TextSecondary, fontSize = 14.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activeShareFiles, key = { it.path }) { item ->
                            val isMedia = listOf("mp4", "mkv", "avi", "mov", "webm", "ts", "mp3", "m4a", "flac").any { item.name.endsWith(it, ignoreCase = true) }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .dpadFocusable(
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = {
                                            if (item.isDirectory) {
                                                currentConnectedShare?.let { config ->
                                                    viewModel.connectNetworkShare(config, item.path)
                                                }
                                            } else if (isMedia) {
                                                currentConnectedShare?.let { config ->
                                                    viewModel.streamNetworkMedia(config, item)
                                                }
                                            } else {
                                                viewModel.showToast("Đã chọn file mạng: ${item.name}")
                                            }
                                        }
                                    ),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isMedia) CyanPrimary.copy(alpha = 0.4f) else DarkBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (item.isDirectory) CyanPrimary.copy(alpha = 0.15f) else if (isMedia) AccentOrange.copy(alpha = 0.15f) else DarkCard,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    if (item.isDirectory) Icons.Default.Folder else if (isMedia) Icons.Default.Movie else Icons.AutoMirrored.Filled.InsertDriveFile,
                                                    contentDescription = null,
                                                    tint = if (item.isDirectory) CyanPrimary else if (isMedia) AccentOrange else TextSecondary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column {
                                            Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (item.isDirectory) "Thư mục mạng" else formatFileSize(item.size), color = TextSecondary, fontSize = 11.sp)
                                        }
                                    }

                                    if (isMedia) {
                                        Button(
                                            onClick = {
                                                currentConnectedShare?.let { config ->
                                                    viewModel.streamNetworkMedia(config, item)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                                currentConnectedShare?.let { config ->
                                                    viewModel.streamNetworkMedia(config, item)
                                                }
                                            })
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Phát ExoPlayer", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Local Files container
        if (fileList.isEmpty()) {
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
                    Text(stringResource(R.string.file_empty_directory), color = TextSecondary, fontSize = 14.sp)
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(fileList, key = { it.file.absolutePath }) { item ->
                    TvFileGridItem(
                        item = item,
                        onClick = {
                            if (item.isDirectory) {
                                currentDirectory = item.file
                            } else {
                                handleOpenFile(item, viewModel, context)
                            }
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(fileList, key = { it.file.absolutePath }) { item ->
                    TvFileListItem(
                        item = item,
                        onClick = {
                            if (item.isDirectory) {
                                currentDirectory = item.file
                            } else {
                                handleOpenFile(item, viewModel, context)
                            }
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
fun TvFileGridItem(
    item: FileItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(
                shape = RoundedCornerShape(14.dp),
                onClick = onClick
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isDirectory) DarkCard else DarkSurface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, DarkBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = getIconBgColor(item),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = getFileIcon(item),
                        contentDescription = null,
                        tint = getIconColor(item),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.name,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (item.isDirectory) stringResource(R.string.file_type_directory) else formatFileSize(item.sizeBytes),
                color = TextSecondary,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun TvFileListItem(
    item: FileItem,
    onClick: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateStr = remember(item.lastModified) { dateFormat.format(Date(item.lastModified)) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(
                shape = RoundedCornerShape(12.dp),
                onClick = onClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isDirectory) DarkCard else DarkSurface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, DarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = getIconBgColor(item),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = getFileIcon(item),
                        contentDescription = null,
                        tint = getIconColor(item),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${if (item.isDirectory) stringResource(R.string.file_type_subdirectory) else formatFileSize(item.sizeBytes)} • $dateStr",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            if (!item.isDirectory) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = getIconColor(item).copy(alpha = 0.15f),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = item.extension.uppercase().ifEmpty { "FILE" },
                        color = getIconColor(item),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun getFileIcon(item: FileItem): ImageVector {
    return when {
        item.isDirectory -> Icons.Default.Folder
        item.extension == "apk" -> Icons.Default.Android
        listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension) -> Icons.Default.Movie
        listOf("mp3", "m4a", "flac", "wav", "aac").contains(item.extension) -> Icons.Default.Audiotrack
        listOf("jpg", "jpeg", "png", "webp", "gif").contains(item.extension) -> Icons.Default.Image
        listOf("zip", "rar", "7z", "tar", "gz").contains(item.extension) -> Icons.Default.FolderZip
        listOf("txt", "log", "json", "pdf", "xml").contains(item.extension) -> Icons.Default.Description
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

private fun getIconColor(item: FileItem): Color {
    return when {
        item.isDirectory -> CyanPrimary
        item.extension == "apk" -> EmeraldTertiary
        listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension) -> AccentOrange
        listOf("mp3", "m4a", "flac", "wav", "aac").contains(item.extension) -> IndigoSecondary
        listOf("jpg", "jpeg", "png", "webp", "gif").contains(item.extension) -> Color(0xFFE879F9)
        else -> Color.LightGray
    }
}

private fun getIconBgColor(item: FileItem): Color {
    return getIconColor(item).copy(alpha = 0.15f)
}

private fun handleOpenFile(item: FileItem, viewModel: HubitViewModel, context: Context) {
    when (item.extension) {
        "apk" -> viewModel.installApkFile(item.file.absolutePath)
        "mp4", "mkv", "avi", "mov", "webm", "ts" -> viewModel.playVideo(item.name, item.file.absolutePath)
        "mp3", "m4a", "flac", "wav" -> viewModel.playVideo(item.name, item.file.absolutePath)
        else -> viewModel.showToast(context.getString(R.string.file_selected_toast, item.name, formatFileSize(item.sizeBytes)))
    }
}

private fun detectStorageDrives(context: Context): List<StorageDrive> {
    val drives = mutableListOf<StorageDrive>()

    // Hubit downloads dir
    val hubitDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
    if (!hubitDir.exists()) hubitDir.mkdirs()
    val existing = hubitDir.listFiles()
    if (existing == null || existing.isEmpty()) {
        try {
            File(hubitDir, "Kiem_Hiep_3D_v2.4.apk").writeBytes(ByteArray(1024 * 50))
            File(hubitDir, "Trailer_Phim_Bom_Tan_4K.mp4").writeBytes(ByteArray(1024 * 150))
            File(hubitDir, "Danh_Sach_Kenh_IPTV.m3u").writeText("#EXTINF:-1,VTV1 HD\nhttps://example.com/vtv1.m3u8\n")
            File(hubitDir, "Ca_Khuc_Bat_Hu.mp3").writeBytes(ByteArray(1024 * 30))
            File(hubitDir, "Phim_Bo").mkdirs()
            File(hubitDir, "Ung_Dung_TV").mkdirs()
        } catch (e: Exception) {
            // Ignored
        }
    }
    drives.add(StorageDrive(context.getString(R.string.settings_storage_internal_hubit), hubitDir.absolutePath, Icons.Default.Download, false))

    // Internal primary storage
    val internalStorage = Environment.getExternalStorageDirectory()
    drives.add(StorageDrive(context.getString(R.string.storage_internal), internalStorage.absolutePath, Icons.Default.Storage, false))

    // System download folder
    val publicDownload = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    if (publicDownload.exists()) {
        drives.add(StorageDrive(context.getString(R.string.storage_tv_downloads), publicDownload.absolutePath, Icons.Default.FolderSpecial, false))
    }

    // External USB/SD card detection
    try {
        val storageRoot = File("/storage")
        if (storageRoot.exists() && storageRoot.isDirectory) {
            storageRoot.listFiles()?.forEach { file ->
                if (file.isDirectory && file.canRead() && file.name != "emulated" && file.name != "self") {
                    drives.add(
                        StorageDrive(
                            name = context.getString(R.string.storage_usb, file.name),
                            path = file.absolutePath,
                            icon = Icons.Default.Usb,
                            isRemovable = true
                        )
                    )
                }
            }
        }
    } catch (e: Exception) {
        // Ignored
    }

    return drives
}
