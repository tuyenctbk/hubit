package com.example.ui.screens

import android.os.Environment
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import com.example.ui.viewmodel.HubitViewModel
import java.io.File

@Composable
fun TvFileBrowserSubScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current

    val networkShares by viewModel.networkShares.collectAsState()
    val activeShareFiles by viewModel.activeShareFiles.collectAsState()
    val isNetworkLoading by viewModel.isNetworkLoading.collectAsState()
    val networkTransferState by viewModel.networkTransferState.collectAsState()
    val currentConnectedShare by viewModel.currentConnectedShare.collectAsState()
    val currentSharePath by viewModel.currentSharePath.collectAsState()

    var isNetworkMode by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var editingShare by remember { mutableStateOf<NetworkShareConfig?>(null) }

    val storageDrives = remember { detectStorageDrives(context) }
    var selectedDrive by remember { mutableStateOf(storageDrives.firstOrNull()?.path ?: "") }
    var currentDirectory by remember {
        mutableStateOf(
            File(selectedDrive.ifEmpty {
                (context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir).absolutePath
            })
        )
    }

    val appSettings by viewModel.appSettings.collectAsState()
    var isGridView by remember(appSettings.defaultViewMode) {
        mutableStateOf(appSettings.defaultViewMode != "LIST")
    }
    var filterType by remember { mutableStateOf("ALL") }
    var sortOption by remember { mutableStateOf(FileSortOption.NAME_ASC) }
    var searchQuery by remember { mutableStateOf("") }
    var ftpSearchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var previewImageFile by remember { mutableStateOf<FileItem?>(null) }
    var pendingDeleteLocalFile by remember { mutableStateOf<FileItem?>(null) }
    var pendingRenameFile by remember { mutableStateOf<FileItem?>(null) }
    var pendingDeleteShare by remember { mutableStateOf<NetworkShareConfig?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    var rawFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }

    LaunchedEffect(currentDirectory, refreshTick) {
        rawFiles = withContext(Dispatchers.IO) {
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
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    val fileList = remember(rawFiles, filterType, searchQuery, sortOption) {
        val filtered = rawFiles.filter { item ->
            val matchesSearch = searchQuery.isBlank() || item.name.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterType) {
                "FOLDERS" -> item.isDirectory
                "APK" -> item.extension == "apk"
                "VIDEO" -> listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension)
                "AUDIO" -> listOf("mp3", "m4a", "flac", "wav", "aac", "ogg").contains(item.extension)
                "IMAGE" -> listOf("jpg", "jpeg", "png", "webp", "gif").contains(item.extension)
                else -> true
            }
            matchesSearch && matchesFilter
        }
        sortFileItems(filtered, sortOption)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TvFileBrowserHeaderCard(
            storageDrives = storageDrives,
            selectedDrive = selectedDrive,
            isNetworkMode = isNetworkMode,
            isGridView = isGridView,
            sortOption = sortOption,
            currentDirectory = currentDirectory,
            searchQuery = searchQuery,
            filterType = filterType,
            currentConnectedShare = currentConnectedShare,
            currentSharePath = currentSharePath,
            ftpSearchQuery = ftpSearchQuery,
            onSelectDrive = { drive ->
                isNetworkMode = false
                selectedDrive = drive.path
                searchQuery = ""
                currentDirectory = File(drive.path)
            },
            onSelectNetworkMode = { isNetworkMode = true },
            onSelectSortOption = { sortOption = it },
            onOpenNewFolder = { showNewFolderDialog = true },
            onSelectViewMode = { grid ->
                isGridView = grid
                viewModel.updateSettings(appSettings.copy(defaultViewMode = if (grid) "GRID" else "LIST"))
            },
            onNavigateUpLocal = {
                val rootPath = selectedDrive.trimEnd('/')
                val curPath = currentDirectory.absolutePath.trimEnd('/')
                if (rootPath.isNotEmpty() && curPath == rootPath) {
                    return@TvFileBrowserHeaderCard
                }
                currentDirectory.parentFile?.let { parent ->
                    if (parent.canRead()) {
                        searchQuery = ""
                        currentDirectory = parent
                    }
                }
            },
            onSearchQueryChange = { searchQuery = it },
            onSelectFilterType = { filterType = it },
            onFtpSearchQueryChange = { ftpSearchQuery = it },
            onDisconnectShare = {
                ftpSearchQuery = ""
                viewModel.disconnectNetworkShare()
            },
            onAddShare = {
                editingShare = null
                showShareDialog = true
            },
            onNavigateUpShare = {
                ftpSearchQuery = ""
                viewModel.navigateShareUp()
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (isNetworkMode) {
            FtpNetworkBrowserContent(
                networkShares = networkShares,
                activeShareFiles = activeShareFiles,
                searchQuery = ftpSearchQuery,
                isNetworkLoading = isNetworkLoading,
                networkTransferState = networkTransferState,
                currentConnectedShare = currentConnectedShare,
                viewModel = viewModel,
                onAddShare = {
                    editingShare = null
                    showShareDialog = true
                },
                onEditShare = { share ->
                    editingShare = share
                    showShareDialog = true
                },
                onDeleteShare = { share -> pendingDeleteShare = share },
                onClearSearch = { ftpSearchQuery = "" }
            )
        } else {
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
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(fileList, key = { it.file.absolutePath }) { item ->
                        TvFileGridItem(
                            item = item,
                            onClick = {
                                if (item.isDirectory) {
                                    searchQuery = ""
                                    currentDirectory = item.file
                                } else {
                                    handleOpenFile(item, viewModel, context) { previewImageFile = it }
                                }
                            },
                            onAddToHub = { viewModel.addLocalFileToHub(item.file) },
                            onRename = { pendingRenameFile = item },
                            onShare = { shareLocalFile(context, item.file, viewModel) },
                            onDelete = { pendingDeleteLocalFile = item }
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(fileList, key = { it.file.absolutePath }) { item ->
                        TvFileListItem(
                            item = item,
                            onClick = {
                                if (item.isDirectory) {
                                    searchQuery = ""
                                    currentDirectory = item.file
                                } else {
                                    handleOpenFile(item, viewModel, context) { previewImageFile = it }
                                }
                            },
                            onAddToHub = { viewModel.addLocalFileToHub(item.file) },
                            onRename = { pendingRenameFile = item },
                            onShare = { shareLocalFile(context, item.file, viewModel) },
                            onDelete = { pendingDeleteLocalFile = item }
                        )
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        CreateFolderDialog(
            onConfirm = { name ->
                viewModel.createLocalFolder(currentDirectory, name) { refreshTick++ }
                showNewFolderDialog = false
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showShareDialog) {
        NetworkShareFormDialog(
            initial = editingShare,
            onDismiss = { showShareDialog = false },
            onSave = { config ->
                if (editingShare == null) {
                    viewModel.addNetworkShare(config)
                } else {
                    viewModel.updateNetworkShare(config)
                }
                showShareDialog = false
            }
        )
    }

    previewImageFile?.let { img ->
        ImageViewerDialog(
            title = img.name,
            pathOrUrl = img.file.absolutePath,
            onDismiss = { previewImageFile = null }
        )
    }

    pendingDeleteLocalFile?.let { target ->
        ConfirmDeleteItemDialog(
            itemTitle = target.name,
            isLocalFile = true,
            onConfirm = {
                viewModel.deleteLocalFileFromBrowser(target.file) { refreshTick++ }
                pendingDeleteLocalFile = null
            },
            onDismiss = { pendingDeleteLocalFile = null }
        )
    }

    pendingDeleteShare?.let { share ->
        ConfirmDeleteItemDialog(
            itemTitle = share.name,
            isLocalFile = false,
            onConfirm = {
                viewModel.deleteNetworkShare(share)
                pendingDeleteShare = null
            },
            onDismiss = { pendingDeleteShare = null }
        )
    }

    pendingRenameFile?.let { target ->
        RenameFileDialog(
            initialName = target.name,
            onConfirm = { trimmed ->
                if (trimmed.isNotEmpty() && trimmed != target.name) {
                    viewModel.renameLocalFile(target.file, trimmed) { refreshTick++ }
                }
                pendingRenameFile = null
            },
            onDismiss = { pendingRenameFile = null }
        )
    }
}
