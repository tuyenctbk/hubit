package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HubScreen(viewModel: HubitViewModel) {
    val mainTab by viewModel.hubSubTab.collectAsState() // 0: Library, 1: IPTV, 2: Apps, 3: Files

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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val hubTabs = listOf(
                Triple(0, stringResource(R.string.hub_tab_library), Icons.Default.Folder),
                Triple(1, stringResource(R.string.hub_tab_iptv), Icons.Default.Tv),
                Triple(2, stringResource(R.string.hub_tab_hidden_apps), Icons.Default.Apps),
                Triple(3, stringResource(R.string.hub_tab_tv_files), Icons.Default.FolderOpen)
            )
            hubTabs.forEach { (tabIndex, label, icon) ->
                val isSelected = mainTab == tabIndex
                Surface(
                    onClick = { viewModel.setHubSubTab(tabIndex) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) CyanPrimary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_tab_$tabIndex")
                        .dpadFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isSelected) Color.Black else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (mainTab) {
            0 -> SmartLibrarySubScreen(viewModel)
            1 -> IptvLiveTvSubScreen(viewModel)
            2 -> SideloadLauncherSubScreen(viewModel)
            3 -> TvFileBrowserSubScreen(viewModel)
        }
    }
}

@Composable
fun ConfirmDeleteItemDialog(
    itemTitle: String,
    isLocalFile: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        modifier = Modifier.testTag("confirm_delete_dialog"),
        title = {
            Text(text = stringResource(R.string.confirm_delete_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Text(
                text = if (isLocalFile) {
                    stringResource(R.string.confirm_delete_msg, itemTitle)
                } else {
                    stringResource(R.string.confirm_delete_msg_remote, itemTitle)
                }
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier
                    .testTag("confirm_delete_btn")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Text(text = stringResource(R.string.action_delete), color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .testTag("cancel_delete_btn")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Text(text = stringResource(R.string.action_cancel), color = TextPrimary)
            }
        }
    )
}

@Composable
fun ImageViewerDialog(
    title: String,
    pathOrUrl: String,
    onDismiss: () -> Unit
) {
    val isRemote = remember(pathOrUrl) { isRemoteMediaPath(pathOrUrl) }
    var bitmap by remember(pathOrUrl) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pathOrUrl) { mutableStateOf(!isRemote) }
    var loadError by remember(pathOrUrl) { mutableStateOf(false) }

    LaunchedEffect(pathOrUrl, isRemote) {
        if (isRemote) {
            isLoading = false
            loadError = false
            return@LaunchedEffect
        }
        isLoading = true
        loadError = false
        val decoded = withContext(Dispatchers.IO) {
            decodeScaledLocalBitmap(pathOrUrl, maxDim = 1920)
        }
        bitmap = decoded
        loadError = decoded == null
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            when {
                isRemote -> {
                    AsyncImage(
                        model = pathOrUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        onError = { loadError = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp, bottom = 16.dp, start = 16.dp, end = 16.dp)
                    )
                    if (loadError) {
                        Text(
                            text = stringResource(R.string.hub_image_load_error),
                            color = TextSecondary,
                            fontSize = 15.sp,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                    }
                }
                isLoading -> {
                    CircularProgressIndicator(color = CyanPrimary, modifier = Modifier.align(Alignment.Center))
                }
                loadError || bitmap == null -> {
                    Text(
                        text = stringResource(R.string.hub_image_load_error),
                        color = TextSecondary,
                        fontSize = 15.sp,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                }
                else -> {
                    bitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 64.dp, bottom = 16.dp, start = 16.dp, end = 16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .testTag("image_viewer_close_button")
                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                        .dpadFocusable(shape = CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                }
            }
        }
    }
}

private fun decodeScaledLocalBitmap(path: String, maxDim: Int): Bitmap? {
    if (path.isBlank()) return null
    if (isRemoteMediaPath(path)) return null
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }.getOrNull()
}

internal fun isRemoteMediaPath(pathOrUrl: String): Boolean {
    return pathOrUrl.startsWith("http://", ignoreCase = true) ||
        pathOrUrl.startsWith("https://", ignoreCase = true)
}
