package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.HubitViewModel
import java.io.File

@Composable
fun CreateFolderDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = TextPrimary,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.testTag("create_folder_dialog"),
        title = {
            Text(stringResource(R.string.file_new_folder_title), fontWeight = FontWeight.Bold, color = TextPrimary)
        },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = { Text(stringResource(R.string.file_new_folder_hint)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = DarkBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_folder_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(folderName.trim()) },
                enabled = folderName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                modifier = Modifier.testTag("create_folder_confirm_btn")
            ) {
                Text(stringResource(R.string.action_save), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextPrimary)
            }
        }
    )
}

@Composable
fun RenameFileDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = TextPrimary,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(stringResource(R.string.file_rename_dialog_title), fontWeight = FontWeight.Bold, color = TextPrimary)
        },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.file_rename_label)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = DarkBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_file_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newName.trim()) },
                enabled = newName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
            ) {
                Text(stringResource(R.string.action_save), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextPrimary)
            }
        }
    )
}

fun handleOpenFile(
    item: FileItem,
    viewModel: HubitViewModel,
    context: Context,
    onPreviewImage: (FileItem) -> Unit
) {
    when (item.extension) {
        "apk" -> viewModel.installApkFile(item.file.absolutePath)
        "mp4", "mkv", "avi", "mov", "webm", "ts", "mp3", "m4a", "flac", "wav", "aac", "ogg" ->
            viewModel.playVideo(item.name, item.file.absolutePath)
        "jpg", "jpeg", "png", "webp", "gif" -> onPreviewImage(item)
        else -> viewModel.showToast(context.getString(R.string.file_selected_toast, item.name, formatFileSize(item.sizeBytes)))
    }
}

fun shareLocalFile(context: Context, file: File, viewModel: HubitViewModel) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase())
            ?: "*/*"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, file.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }.onFailure {
        viewModel.showToast(context.getString(R.string.file_share_error_toast))
    }
}

fun detectStorageDrives(context: Context): List<StorageDrive> {
    val drives = mutableListOf<StorageDrive>()
    val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val hubitDir = File(baseDir, "Hubit")
    if (!hubitDir.exists()) hubitDir.mkdirs()
    drives.add(StorageDrive(context.getString(R.string.settings_storage_internal_hubit), hubitDir.absolutePath, Icons.Default.Download, false))

    val internalStorage = Environment.getExternalStorageDirectory()
    drives.add(StorageDrive(context.getString(R.string.storage_internal), internalStorage.absolutePath, Icons.Default.Storage, false))

    val publicDownload = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    if (publicDownload.exists()) {
        drives.add(StorageDrive(context.getString(R.string.storage_tv_downloads), publicDownload.absolutePath, Icons.Default.FolderSpecial, false))
    }

    runCatching {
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
    }
    return drives.distinctBy { it.path }
}
