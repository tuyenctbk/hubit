package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun SettingsScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current
    val settings by viewModel.appSettings.collectAsState()
    var showPortDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportBackupToUri(it) }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importBackupFromUri(it) }
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            SettingsHeaderCard(onQuickOptimize = { viewModel.startBackgroundOptimization() })
        }

        item {
            SettingsStorageSection(
                settings = settings,
                onUpdateSettings = { viewModel.updateSettings(it) }
            )
        }

        item {
            SettingsScheduleSection(
                settings = settings,
                onUpdateSettings = { viewModel.updateSettings(it) }
            )
        }

        item {
            SettingsPerformanceSection(
                settings = settings,
                onUpdateSettings = { viewModel.updateSettings(it) },
                onOpenPortDialog = { showPortDialog = true }
            )
        }

        item {
            val streamUnavailable = stringResource(R.string.error_stream_unavailable)
            SettingsBackupSection(
                onExport = {
                    try {
                        exportBackupLauncher.launch("hubit-backup.json")
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showToast(streamUnavailable)
                    }
                },
                onImport = {
                    try {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showToast(streamUnavailable)
                    }
                }
            )
        }

        item {
            SettingsLanguageSection(
                currentLang = settings.appLanguage,
                onSelectLanguage = { code ->
                    viewModel.setAppLanguage(code)
                    (context as? Activity)?.recreate()
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showPortDialog) {
        SettingsPortDialog(
            currentPort = settings.webServerPort,
            onApply = { parsed ->
                viewModel.setWebServerPort(parsed)
                showPortDialog = false
            },
            onDismiss = { showPortDialog = false }
        )
    }
}
