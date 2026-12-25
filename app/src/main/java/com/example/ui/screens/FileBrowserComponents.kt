package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

enum class FileSortOption {
    NAME_ASC,
    NAME_DESC,
    DATE_DESC,
    SIZE_DESC
}

fun sortFileItems(items: List<FileItem>, sortOption: FileSortOption): List<FileItem> {
    val secondaryComparator: Comparator<FileItem> = when (sortOption) {
        FileSortOption.NAME_ASC -> compareBy { it.name.lowercase() }
        FileSortOption.NAME_DESC -> compareByDescending { it.name.lowercase() }
        FileSortOption.DATE_DESC -> compareByDescending<FileItem> { it.lastModified }.thenBy { it.name.lowercase() }
        FileSortOption.SIZE_DESC -> compareByDescending<FileItem> { it.sizeBytes }.thenBy { it.name.lowercase() }
    }
    return items.sortedWith(compareBy<FileItem> { !it.isDirectory }.then(secondaryComparator))
}

@Composable
fun TvFileGridItem(
    item: FileItem,
    onClick: () -> Unit,
    onAddToHub: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(shape = RoundedCornerShape(14.dp), onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = if (item.isDirectory) DarkCard else DarkSurface),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.file_more_actions_cd),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                FileActionsDropdown(
                    expanded = menuExpanded,
                    isDirectory = item.isDirectory,
                    onDismiss = { menuExpanded = false },
                    onAddToHub = onAddToHub,
                    onRename = onRename,
                    onShare = onShare,
                    onDelete = onDelete
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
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
}

@Composable
fun TvFileListItem(
    item: FileItem,
    onClick: () -> Unit,
    onAddToHub: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateStr = remember(item.lastModified) { dateFormat.format(Date(item.lastModified)) }
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (item.isDirectory) DarkCard else DarkSurface),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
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
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.file_more_actions_cd),
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                FileActionsDropdown(
                    expanded = menuExpanded,
                    isDirectory = item.isDirectory,
                    onDismiss = { menuExpanded = false },
                    onAddToHub = onAddToHub,
                    onRename = onRename,
                    onShare = onShare,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun FileActionsDropdown(
    expanded: Boolean,
    isDirectory: Boolean = false,
    onDismiss: () -> Unit,
    onAddToHub: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = DarkSurface) {
        if (!isDirectory) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.file_action_add_to_hub), color = TextPrimary) },
                leadingIcon = { Icon(Icons.Default.LibraryAdd, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onAddToHub() }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.file_action_rename), color = TextPrimary) },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = IndigoSecondary, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onRename() }
        )
        if (!isDirectory) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.file_action_share), color = TextPrimary) },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onShare() }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = Color(0xFFEF4444)) },
            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

private fun getFileIcon(item: FileItem): ImageVector {
    return when {
        item.isDirectory -> Icons.Default.Folder
        item.extension == "apk" -> Icons.Default.Android
        listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension) -> Icons.Default.Movie
        listOf("mp3", "m4a", "flac", "wav", "aac", "ogg").contains(item.extension) -> Icons.Default.Audiotrack
        listOf("jpg", "jpeg", "png", "webp", "gif").contains(item.extension) -> Icons.Default.Image
        listOf("zip", "rar", "7z", "tar", "gz").contains(item.extension) -> Icons.Default.FolderZip
        listOf("txt", "log", "json", "pdf", "xml").contains(item.extension) -> Icons.Default.Description
        else -> Icons.Default.InsertDriveFile
    }
}

private fun getIconColor(item: FileItem): Color {
    return when {
        item.isDirectory -> CyanPrimary
        item.extension == "apk" -> EmeraldTertiary
        listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(item.extension) -> AccentOrange
        listOf("mp3", "m4a", "flac", "wav", "aac", "ogg").contains(item.extension) -> IndigoSecondary
        listOf("jpg", "jpeg", "png", "webp", "gif").contains(item.extension) -> Color(0xFFE879F9)
        else -> Color.LightGray
    }
}

private fun getIconBgColor(item: FileItem): Color = getIconColor(item).copy(alpha = 0.15f)
