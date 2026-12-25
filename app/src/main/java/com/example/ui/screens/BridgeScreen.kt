package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.bridge.QrCodeGenerator
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun BridgeScreen(
    viewModel: HubitViewModel,
    onOpenUrlInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val localIp by viewModel.localIpAddress.collectAsState()
    val isLanConnected by viewModel.isLanConnected.collectAsState()
    val isServerRunning by viewModel.isServerRunning.collectAsState()
    val clipboardItems by viewModel.clipboardHistory.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    var textToSend by remember { mutableStateOf("") }
    var showClearClipboardDialog by remember { mutableStateOf(false) }
    val port = settings.webServerPort.takeIf { it in 1024..65535 } ?: 8080
    val hasValidIp = isLanConnected && localIp.isNotBlank()
    val displayUrl = if (hasValidIp) "http://$localIp:$port" else stringResource(R.string.bridge_offline_ip_placeholder)
    val webDashboardUrl = if (hasValidIp) viewModel.getBridgeDashboardUrl(localIp, settings) else ""
    val qrBitmap = remember(webDashboardUrl) {
        if (webDashboardUrl.isBlank()) null else QrCodeGenerator.generateQrBitmap(webDashboardUrl, sizePx = 512)
    }
    val urlCopiedToast = stringResource(R.string.bridge_copied_toast)
    val copyToTvToast = stringResource(R.string.bridge_copied_to_tv)

    val copyUrlToClipboard: () -> Unit = {
        if (webDashboardUrl.isNotBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("HubitBridgeUrl", webDashboardUrl))
            viewModel.showToast(urlCopiedToast)
        }
    }

    if (showClearClipboardDialog) {
        ClearClipboardConfirmDialog(
            onConfirm = {
                viewModel.clearAllClipboard()
                showClearClipboardDialog = false
            },
            onDismiss = { showClearClipboardDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bridge_lazy_column")
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (!isLanConnected || !hasValidIp) {
            item {
                BridgeOfflineWarningCard(onRefresh = { viewModel.refreshNetworkInfo() })
            }
        }

        item {
            BridgeServerCard(
                isServerRunning = isServerRunning,
                port = port,
                displayUrl = displayUrl,
                hasValidIp = hasValidIp,
                settings = settings,
                qrBitmap = qrBitmap,
                webDashboardUrl = webDashboardUrl,
                onToggleServer = { if (it) viewModel.startServer() else viewModel.stopServer() },
                onCopyUrl = copyUrlToClipboard,
                onRegeneratePin = { viewModel.regenerateBridgePin() },
                onTogglePin = { viewModel.toggleBridgePin(it) }
            )
        }

        item {
            BridgeClipboardSenderCard(
                textToSend = textToSend,
                onTextChange = { textToSend = it },
                onSend = {
                    viewModel.addClipboardText(textToSend)
                    textToSend = ""
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bridge_history_title, clipboardItems.size),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                if (clipboardItems.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showClearClipboardDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .testTag("bridge_clipboard_clear_btn")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.bridge_clipboard_clear_all), color = Color(0xFFEF4444), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (clipboardItems.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.bridge_history_empty), color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        } else {
            items(clipboardItems, key = { it.id }) { item ->
                BridgeClipboardItemCard(
                    item = item,
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("HubitCopy", item.content))
                        viewModel.showToast(copyToTvToast)
                    },
                    onOpenUrl = onOpenUrlInBrowser,
                    onDelete = { viewModel.deleteClipboardItem(item.id) }
                )
            }
        }
    }
}
