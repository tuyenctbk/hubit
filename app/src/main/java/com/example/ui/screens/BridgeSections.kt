package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.ClipboardEntity
import com.example.data.model.AppSettings
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable

@Composable
fun BridgeOfflineWarningCard(onRefresh: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bridge_offline_warning_card"),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.14f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.bridge_offline_title), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(stringResource(R.string.bridge_offline_desc), color = TextSecondary, fontSize = 12.sp)
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .testTag("bridge_offline_refresh_btn")
                    .dpadFocusable(shape = CircleShape)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_refresh), tint = CyanPrimary)
            }
        }
    }
}

@Composable
fun BridgeServerCard(
    isServerRunning: Boolean,
    port: Int,
    displayUrl: String,
    hasValidIp: Boolean,
    settings: AppSettings,
    qrBitmap: ImageBitmap?,
    webDashboardUrl: String,
    onToggleServer: (Boolean) -> Unit,
    onCopyUrl: () -> Unit,
    onRegeneratePin: () -> Unit,
    onTogglePin: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyanPrimary.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color = if (isServerRunning) EmeraldTertiary.copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = if (isServerRunning) EmeraldTertiary else Color.Red)
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = if (isServerRunning) stringResource(R.string.bridge_server_running) else stringResource(R.string.bridge_server_stopped),
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(stringResource(R.string.bridge_local_network, port), color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Switch(
                    checked = isServerRunning,
                    onCheckedChange = onToggleServer,
                    modifier = Modifier
                        .testTag("bridge_server_switch")
                        .dpadFocusable(shape = RoundedCornerShape(16.dp)),
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CyanPrimary)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                val pinChip = @Composable {
                    if (settings.bridgePinEnabled && settings.bridgePin.length == 4) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(color = EmeraldTertiary.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.bridge_pin_label, settings.bridgePin),
                                    color = EmeraldTertiary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                if (maxWidth < 450.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.bridge_ip_header), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(displayUrl, color = CyanPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            pinChip()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(stringResource(R.string.bridge_qr_hint), color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onCopyUrl,
                                enabled = hasValidIp,
                                modifier = Modifier.testTag("bridge_copy_url_button").dpadFocusable(shape = RoundedCornerShape(10.dp)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.bridge_btn_copy), color = CyanPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                        BridgeQrBox(qrBitmap = qrBitmap, url = webDashboardUrl, qrSize = 136.dp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.bridge_ip_header), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(displayUrl, color = CyanPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            pinChip()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(stringResource(R.string.bridge_qr_hint), color = TextSecondary, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onCopyUrl,
                                enabled = hasValidIp,
                                modifier = Modifier.testTag("bridge_copy_url_button").dpadFocusable(shape = RoundedCornerShape(10.dp)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.bridge_btn_copy), color = CyanPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        BridgeQrBox(qrBitmap = qrBitmap, url = webDashboardUrl, qrSize = 128.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.bridge_pin_toggle_title), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.bridge_pin_toggle_desc), color = TextSecondary, fontSize = 11.sp)
                }
                if (settings.bridgePinEnabled) {
                    OutlinedButton(
                        onClick = onRegeneratePin,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("bridge_pin_regenerate_button")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.bridge_pin_regenerate), color = CyanPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Switch(
                    checked = settings.bridgePinEnabled,
                    onCheckedChange = onTogglePin,
                    modifier = Modifier
                        .testTag("bridge_pin_switch")
                        .dpadFocusable(shape = RoundedCornerShape(16.dp)),
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = EmeraldTertiary)
                )
            }
        }
    }
}

@Composable
fun BridgeClipboardSenderCard(
    textToSend: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.bridge_clipboard_title),
                color = CyanPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = textToSend,
                    onValueChange = onTextChange,
                    placeholder = { Text(stringResource(R.string.bridge_clipboard_placeholder), color = TextSecondary) },
                    modifier = Modifier.weight(1f).testTag("bridge_clipboard_input"),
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
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("bridge_clipboard_send_button")
                        .dpadFocusable(shape = RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.bridge_btn_send), color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BridgeClipboardItemCard(
    item: ClipboardEntity,
    onCopy: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.content, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(stringResource(R.string.bridge_source_prefix, item.senderName), color = TextSecondary, fontSize = 11.sp)
            }
            Row {
                IconButton(onClick = onCopy, modifier = Modifier.dpadFocusable(shape = CircleShape)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy), tint = CyanPrimary)
                }
                val trimmedContent = item.content.trim()
                val isSingleLineUrl = !trimmedContent.contains('\n') && !trimmedContent.contains(' ') &&
                    (trimmedContent.startsWith("http://", ignoreCase = true) ||
                        trimmedContent.startsWith("https://", ignoreCase = true))
                if (isSingleLineUrl) {
                    IconButton(onClick = { onOpenUrl(trimmedContent) }, modifier = Modifier.dpadFocusable(shape = CircleShape)) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.action_open), tint = EmeraldTertiary)
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("bridge_clipboard_delete_${item.id}").dpadFocusable(shape = CircleShape)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color(0xFFEF4444))
                }
            }
        }
    }
}

@Composable
fun ClearClipboardConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(16.dp),
        title = { Text(stringResource(R.string.bridge_clipboard_clear_title), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.bridge_clipboard_clear_msg)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("bridge_clipboard_confirm_clear_btn").dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Text(stringResource(R.string.action_delete), color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))) {
                Text(stringResource(R.string.action_cancel), color = TextPrimary)
            }
        }
    )
}

@Composable
private fun BridgeQrBox(qrBitmap: ImageBitmap?, url: String, qrSize: Dp) {
    Box(
        modifier = Modifier
            .background(if (qrBitmap != null) Color.White else DarkBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap,
                contentDescription = stringResource(R.string.bridge_qr_content_desc, url),
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(qrSize)
            )
        } else {
            Icon(
                Icons.Default.WifiOff,
                contentDescription = stringResource(R.string.bridge_offline_title),
                tint = TextSecondary,
                modifier = Modifier.size(qrSize * 0.45f)
            )
        }
    }
}
