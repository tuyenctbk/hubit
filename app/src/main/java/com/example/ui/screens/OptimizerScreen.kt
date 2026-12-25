package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.HubItemEntity
import com.example.ui.viewmodel.HubitViewModel
import java.io.File

@Composable
fun OptimizerScreen(viewModel: HubitViewModel) {
    val memoryInfo by viewModel.systemMemoryInfo.collectAsState()
    val allItems by viewModel.allHubItems.collectAsState()
    val optProgress by viewModel.optimizationProgress.collectAsState()
    val diskAnalysis by viewModel.diskAnalysis.collectAsState()
    var pendingDeleteApk by remember { mutableStateOf<HubItemEntity?>(null) }
    var selectedLargePaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val installedApkResiduals = remember(allItems) {
        allItems.filter {
            it.type == "APK" &&
                it.status == "COMPLETED" &&
                !isRemoteMediaPath(it.pathOrUrl) &&
                File(it.pathOrUrl).exists()
        }
    }

    val placeholder = stringResource(R.string.optimizer_scanning_placeholder)
    val ramDisplayText = memoryInfo?.let { "${it.usedRamMb}MB / ${it.totalRamMb}MB" } ?: placeholder
    val storageDisplayText = memoryInfo?.let { "${it.usedStorageGb}GB / ${it.totalStorageGb}GB" } ?: placeholder

    val animatedRamPercent by animateFloatAsState(
        targetValue = ((memoryInfo?.ramUsagePercent ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "ramUsagePercent"
    )
    val animatedStoragePercent by animateFloatAsState(
        targetValue = ((memoryInfo?.storageUsagePercent ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "storageUsagePercent"
    )

    pendingDeleteApk?.let { apkItem ->
        val isLocal = !apkItem.pathOrUrl.startsWith("http://", ignoreCase = true) &&
            !apkItem.pathOrUrl.startsWith("https://", ignoreCase = true)
        ConfirmDeleteItemDialog(
            itemTitle = apkItem.title,
            isLocalFile = isLocal,
            onConfirm = {
                viewModel.deleteHubItem(apkItem.id, deleteLocalFile = true)
                pendingDeleteApk = null
            },
            onDismiss = { pendingDeleteApk = null }
        )
    }

    if (showBulkDeleteConfirm) {
        val selectedFiles = diskAnalysis.largeFiles.filter { it.path in selectedLargePaths }
        if (selectedFiles.isNotEmpty()) {
            ConfirmBulkDeleteLargeFilesDialog(
                count = selectedFiles.size,
                totalBytes = selectedFiles.sumOf { it.sizeBytes },
                onConfirm = {
                    viewModel.deleteLargeFiles(selectedFiles.map { it.path }.toSet())
                    selectedLargePaths = emptySet()
                    showBulkDeleteConfirm = false
                },
                onDismiss = { showBulkDeleteConfirm = false }
            )
        } else {
            showBulkDeleteConfirm = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (optProgress.isRunning || optProgress.isCompleted) {
            item {
                BackgroundOptimizationProgressCard(
                    progress = optProgress,
                    onDismiss = { viewModel.dismissOptimizationProgress() }
                )
            }
        }

        item {
            OptimizerHealthBannerCard(
                ramDisplayText = ramDisplayText,
                storageDisplayText = storageDisplayText,
                animatedRamPercent = animatedRamPercent,
                animatedStoragePercent = animatedStoragePercent,
                onRescan = { viewModel.refreshSystemMemory() }
            )
        }

        item {
            OptimizerQuickBoostRow(
                memoryInfo = memoryInfo,
                onBoostRam = { viewModel.boostRam() },
                onCleanCache = { viewModel.cleanCache() }
            )
        }

        item {
            OptimizerFullCleanerCard(onStartCleaner = { viewModel.startBackgroundOptimization() })
        }

        item {
            OptimizerApkResidualsCard(
                installedApkResiduals = installedApkResiduals,
                onDeleteApk = { pendingDeleteApk = it }
            )
        }

        item {
            OptimizerDiskAnalyzerCard(
                diskAnalysis = diskAnalysis,
                selectedLargePaths = selectedLargePaths,
                onScan = {
                    selectedLargePaths = emptySet()
                    viewModel.runDiskAnalysis()
                },
                onClearJunk = { viewModel.clearTvJunk() },
                onToggleLargePath = { path ->
                    selectedLargePaths = if (path in selectedLargePaths) {
                        selectedLargePaths - path
                    } else {
                        selectedLargePaths + path
                    }
                },
                onToggleSelectAllLarge = {
                    val allPaths = diskAnalysis.largeFiles.map { it.path }.toSet()
                    selectedLargePaths = if (selectedLargePaths.containsAll(allPaths)) emptySet() else allPaths
                },
                onRequestBulkDelete = { showBulkDeleteConfirm = true }
            )
        }
    }
}
