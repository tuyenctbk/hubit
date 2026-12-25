package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.optimizer.DiskAnalysisResult
import com.example.optimizer.LargeFileEntry
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable

@Composable
fun OptimizerDiskAnalyzerCard(
    diskAnalysis: DiskAnalysisResult,
    selectedLargePaths: Set<String>,
    onScan: () -> Unit,
    onClearJunk: () -> Unit,
    onToggleLargePath: (String) -> Unit,
    onToggleSelectAllLarge: () -> Unit,
    onRequestBulkDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PieChart, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(stringResource(R.string.disk_analyzer_title), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(stringResource(R.string.disk_analyzer_desc), color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onScan,
                    enabled = !diskAnalysis.isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                    modifier = Modifier
                        .testTag("optimizer_disk_scan_btn")
                        .dpadFocusable(shape = RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (diskAnalysis.isScanning) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.disk_analyzer_scanning), color = Color.Black, fontWeight = FontWeight.Bold)
                    } else {
                        Text(stringResource(R.string.disk_analyzer_scan_btn), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (diskAnalysis.totalJunkBytes > 0) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.disk_analyzer_detected_summary, formatFileSize(diskAnalysis.totalJunkBytes), diskAnalysis.totalJunkFiles),
                            color = AccentOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(stringResource(R.string.disk_analyzer_detected_sub), color = TextSecondary, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onClearJunk,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                        modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.disk_analyzer_one_click_clean, formatFileSize(diskAnalysis.totalJunkBytes)),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                diskAnalysis.categories.forEach { cat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                when (cat.id) {
                                    "APKS" -> Icons.Default.Android
                                    "CACHE" -> Icons.Default.Speed
                                    "CHUNKS" -> Icons.Default.FolderZip
                                    else -> Icons.Default.Storage
                                },
                                contentDescription = null,
                                tint = CyanPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(cat.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(cat.description, color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                        Text(formatFileSize(cat.totalSizeBytes), color = EmeraldTertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            } else if (diskAnalysis.isCleaned) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.disk_analyzer_no_junk), color = EmeraldTertiary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (diskAnalysis.largeFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkBorder)
                Spacer(modifier = Modifier.height(14.dp))

                val selectedList = diskAnalysis.largeFiles.filter { it.path in selectedLargePaths }
                val selectedBytes = selectedList.sumOf { it.sizeBytes }
                val allSelected = selectedList.size == diskAnalysis.largeFiles.size

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isCompact = maxWidth < 460.dp
                    val actionsRow = @Composable {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = onToggleSelectAllLarge,
                                modifier = Modifier
                                    .testTag("optimizer_select_all_large_btn")
                                    .dpadFocusable(shape = RoundedCornerShape(8.dp)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = stringResource(if (allSelected) R.string.disk_analyzer_deselect_all else R.string.disk_analyzer_select_all),
                                    color = CyanPrimary,
                                    fontSize = 11.sp
                                )
                            }
                            if (selectedList.isNotEmpty()) {
                                Button(
                                    onClick = onRequestBulkDelete,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                    modifier = Modifier
                                        .testTag("optimizer_bulk_delete_large_btn")
                                        .dpadFocusable(shape = RoundedCornerShape(8.dp)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.disk_analyzer_delete_selected, selectedList.size, formatFileSize(selectedBytes)),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    if (isCompact) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.disk_analyzer_large_files_title),
                                color = CyanPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            actionsRow()
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.disk_analyzer_large_files_title),
                                color = CyanPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            actionsRow()
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                diskAnalysis.largeFiles.forEachIndexed { index, entry ->
                    LargeFileSelectionRow(
                        entry = entry,
                        checked = entry.path in selectedLargePaths,
                        index = index,
                        onToggle = { onToggleLargePath(entry.path) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LargeFileSelectionRow(
    entry: LargeFileEntry,
    checked: Boolean,
    index: Int,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .dpadFocusable(shape = RoundedCornerShape(10.dp), onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.testTag("large_file_checkbox_$index"),
            colors = CheckboxDefaults.colors(
                checkedColor = CyanPrimary,
                uncheckedColor = TextSecondary,
                checkmarkColor = Color.Black
            )
        )
        Icon(
            imageVector = when (entry.extension) {
                "apk" -> Icons.Default.Android
                "mp4", "mkv", "avi", "mov", "webm" -> Icons.Default.Movie
                "zip", "rar", "7z" -> Icons.Default.FolderZip
                else -> Icons.Default.InsertDriveFile
            },
            contentDescription = null,
            tint = AccentOrange,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.path,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatFileSize(entry.sizeBytes),
            color = AccentOrange,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun ConfirmBulkDeleteLargeFilesDialog(
    count: Int,
    totalBytes: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        shape = RoundedCornerShape(16.dp),
        title = { Text(stringResource(R.string.disk_analyzer_bulk_confirm_title), color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.disk_analyzer_bulk_confirm_msg, count, formatFileSize(totalBytes)), color = TextSecondary) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier
                    .testTag("optimizer_bulk_delete_confirm_btn")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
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
