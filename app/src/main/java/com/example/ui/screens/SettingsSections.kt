package com.example.ui.screens

import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppSettingsManager
import com.example.data.model.AppSettings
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
import java.io.File

@Composable
fun SettingsHeaderCard(onQuickOptimize: () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isNarrow = maxWidth < 480.dp
        val titleRow = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = CyanPrimary.copy(alpha = 0.2f), modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = CyanPrimary)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.settings_main_title), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text(stringResource(R.string.settings_main_subtitle), color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
        if (isNarrow) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                titleRow()
                Button(
                    onClick = onQuickOptimize,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().dpadFocusable(shape = RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_quick_opt_btn), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                titleRow()
                Button(
                    onClick = onQuickOptimize,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_quick_opt_btn), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SettingsStorageSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val defaultHubitPath = remember(context) {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        File(baseDir, "Hubit").absolutePath
    }
    val publicDownloadsPath = remember {
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
    }
    val removableHubitPath = remember(context) {
        context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
            .drop(1)
            .firstOrNull { it != null && (it.exists() || it.mkdirs()) && it.canWrite() }
            ?.let { File(it, "Hubit").absolutePath }
    }
    val internalHubitLabel = stringResource(R.string.settings_storage_internal_hubit)
    val publicDownloadLabel = stringResource(R.string.settings_storage_public_download)
    val usbDriveLabel = stringResource(R.string.settings_storage_usb_drive)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Default.FolderSpecial,
                title = stringResource(R.string.settings_storage_section_title),
                subtitle = stringResource(R.string.settings_storage_section_sub)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Surface(color = DarkCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_current_storage_label), color = TextSecondary, fontSize = 11.sp)
                        Text(settings.storageLocationName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(settings.customStoragePath, color = CyanPrimary, fontSize = 11.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(stringResource(R.string.settings_storage_quick_select), color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))

            val options = buildList {
                add(
                    Triple(
                        internalHubitLabel,
                        defaultHubitPath,
                        settings.copy(storageLocationName = "$internalHubitLabel (/Download/Hubit)", customStoragePath = defaultHubitPath)
                    )
                )
                add(
                    Triple(
                        publicDownloadLabel,
                        publicDownloadsPath,
                        settings.copy(storageLocationName = "$publicDownloadLabel (/storage/emulated/0/Download)", customStoragePath = publicDownloadsPath)
                    )
                )
                if (removableHubitPath != null) {
                    add(
                        Triple(
                            usbDriveLabel,
                            removableHubitPath,
                            settings.copy(storageLocationName = "$usbDriveLabel ($removableHubitPath)", customStoragePath = removableHubitPath)
                        )
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 550.dp) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { (name, path, target) ->
                            val selected = settings.customStoragePath == path
                            StorageOptionButton(
                                name = name,
                                path = path,
                                isSelected = selected,
                                onClick = {
                                    val dir = File(path)
                                    val writable = (dir.exists() || dir.mkdirs()) && dir.canWrite()
                                    if (writable) {
                                        onUpdateSettings(target)
                                    } else {
                                        onUpdateSettings(settings.copy(storageLocationName = "$internalHubitLabel (/Download/Hubit)", customStoragePath = defaultHubitPath))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        options.forEach { (name, path, target) ->
                            val selected = settings.customStoragePath == path
                            StorageOptionButton(
                                name = name,
                                path = path,
                                isSelected = selected,
                                onClick = {
                                    val dir = File(path)
                                    val writable = (dir.exists() || dir.mkdirs()) && dir.canWrite()
                                    if (writable) {
                                        onUpdateSettings(target)
                                    } else {
                                        onUpdateSettings(settings.copy(storageLocationName = "$internalHubitLabel (/Download/Hubit)", customStoragePath = defaultHubitPath))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_categorize_title),
                description = stringResource(R.string.settings_auto_categorize_desc),
                checked = settings.autoCategorizeDownloads,
                onCheckedChange = { onUpdateSettings(settings.copy(autoCategorizeDownloads = it)) }
            )
        }
    }
}

@Composable
fun SettingsScheduleSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Default.AutoMode,
                title = stringResource(R.string.settings_schedule_section_title),
                subtitle = stringResource(R.string.settings_schedule_section_sub)
            )
            Spacer(modifier = Modifier.height(14.dp))
            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_optimize_title),
                description = stringResource(R.string.settings_auto_optimize_desc),
                checked = settings.autoOptimizeEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(autoOptimizeEnabled = it)) }
            )
            if (settings.autoOptimizeEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.settings_schedule_frequency_label), color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                val schedules = listOf(
                    "STARTUP" to stringResource(R.string.settings_schedule_startup),
                    "HOURS_6" to stringResource(R.string.settings_schedule_hours_6),
                    "HOURS_12" to stringResource(R.string.settings_schedule_hours_12),
                    "DAILY" to stringResource(R.string.settings_schedule_daily),
                    "RAM_85" to stringResource(R.string.settings_schedule_ram_85)
                )
                LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(schedules.size) { index ->
                        val (code, label) = schedules[index]
                        val isSelected = settings.autoOptimizeSchedule == code
                        Surface(
                            onClick = { onUpdateSettings(settings.copy(autoOptimizeSchedule = code)) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) EmeraldTertiary else DarkCard,
                            modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_delete_apk_title),
                description = stringResource(R.string.settings_auto_delete_apk_desc),
                checked = settings.autoCleanApkAfterInstall,
                onCheckedChange = { onUpdateSettings(settings.copy(autoCleanApkAfterInstall = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_clean_exit_title),
                description = stringResource(R.string.settings_auto_clean_exit_desc),
                checked = settings.autoCleanCacheOnExit,
                onCheckedChange = { onUpdateSettings(settings.copy(autoCleanCacheOnExit = it)) }
            )
        }
    }
}

@Composable
fun SettingsPerformanceSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenPortDialog: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, IndigoSecondary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Default.Tune,
                title = stringResource(R.string.settings_performance_section_title),
                subtitle = stringResource(R.string.settings_performance_section_sub)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(stringResource(R.string.settings_threads_label), color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2, 4, 8, 16).forEach { threadCount ->
                    val isSelected = settings.maxDownloadThreads == threadCount
                    Surface(
                        onClick = { onUpdateSettings(settings.copy(maxDownloadThreads = threadCount)) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) CyanPrimary else DarkCard,
                        modifier = Modifier.weight(1f).dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.settings_threads_format, threadCount),
                                color = if (isSelected) Color.Black else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = if (threadCount >= 8) stringResource(R.string.settings_threads_speed_turbo) else stringResource(R.string.settings_threads_speed_standard),
                                color = if (isSelected) Color.Black.copy(alpha = 0.7f) else TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            SettingsToggleRow(
                title = stringResource(R.string.settings_auto_web_title, settings.webServerPort),
                description = stringResource(R.string.settings_auto_web_desc),
                checked = settings.autoStartWebServer,
                onCheckedChange = { onUpdateSettings(settings.copy(autoStartWebServer = it)) }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_web_port_label), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(stringResource(R.string.settings_web_port_current, settings.webServerPort), color = TextSecondary, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onOpenPortDialog,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("settings_change_port_button").dpadFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_web_port_edit), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsBackupSection(
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, AccentOrange.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Default.CloudSync,
                title = stringResource(R.string.settings_backup_section_title),
                subtitle = stringResource(R.string.settings_backup_section_sub)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onExport,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("settings_export_backup_button").dpadFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_backup_export_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onImport,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("settings_import_backup_button").dpadFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_backup_import_btn), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(stringResource(R.string.settings_backup_note), color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
fun SettingsLanguageSection(
    currentLang: String,
    onSelectLanguage: (String) -> Unit
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    val activeLabel = remember(currentLang) {
        if (currentLang.equals("SYSTEM", ignoreCase = true)) {
            null
        } else {
            AppSettingsManager.SUPPORTED_LANGUAGES.firstOrNull {
                it.first.equals(currentLang, ignoreCase = true)
            }?.second
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Default.Language,
                title = stringResource(R.string.settings_language_section_title),
                subtitle = stringResource(R.string.settings_language_section_sub)
            )
            Spacer(modifier = Modifier.height(14.dp))
            val quickOptions = listOf(
                Triple("SYSTEM", stringResource(R.string.settings_language_system), "settings_lang_system"),
                Triple("en", stringResource(R.string.settings_language_en), "settings_lang_en"),
                Triple("vi", stringResource(R.string.settings_language_vi), "settings_lang_vi")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                quickOptions.forEach { (code, label, tag) ->
                    val isSelected = currentLang.equals(code, ignoreCase = true)
                    Surface(
                        onClick = { if (!isSelected) onSelectLanguage(code) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) CyanPrimary else DarkCard,
                        modifier = Modifier.weight(1f).testTag(tag).dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Box(
                            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showLanguageDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_lang_all_button")
                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Icon(Icons.Default.Language, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeLabel != null && !currentLang.equals("en", true) && !currentLang.equals("vi", true)) {
                        "${stringResource(R.string.settings_language_all_btn)} ($activeLabel)"
                    } else {
                        stringResource(R.string.settings_language_all_btn)
                    },
                    color = CyanPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showLanguageDialog) {
        val systemLabel = stringResource(R.string.settings_language_system)
        val allEntries = remember(systemLabel) {
            listOf("SYSTEM" to systemLabel) + AppSettingsManager.SUPPORTED_LANGUAGES
        }
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = DarkSurface,
            titleContentColor = TextPrimary,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(stringResource(R.string.settings_language_dialog_title), fontWeight = FontWeight.Bold)
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allEntries) { (code, nativeLabel) ->
                        val isSelected = currentLang.equals(code, ignoreCase = true)
                        Surface(
                            onClick = {
                                showLanguageDialog = false
                                if (!isSelected) onSelectLanguage(code)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) CyanPrimary else DarkCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_lang_item_$code")
                                .dpadFocusable(shape = RoundedCornerShape(10.dp))
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = nativeLabel,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = { showLanguageDialog = false },
                    modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Text(stringResource(R.string.action_close), color = TextPrimary)
                }
            }
        )
    }
}
