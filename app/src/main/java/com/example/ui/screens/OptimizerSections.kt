package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.HubItemEntity
import com.example.data.model.SystemMemoryInfo
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable

@Composable
fun OptimizerHealthBannerCard(
    ramDisplayText: String,
    storageDisplayText: String,
    animatedRamPercent: Float,
    animatedStoragePercent: Float,
    onRescan: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldTertiary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = EmeraldTertiary, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.optimizer_header_title), color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.optimizer_header_subtitle), color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onRescan,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary),
                    modifier = Modifier.dpadFocusable()
                ) {
                    Icon(Icons.Default.AutoMode, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.optimizer_btn_rescan), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 500.dp) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OptimizerGaugeBox(
                            icon = Icons.Default.Memory,
                            tint = CyanPrimary,
                            title = stringResource(R.string.optimizer_ram_box_title),
                            valueText = ramDisplayText,
                            progress = animatedRamPercent
                        )
                        OptimizerGaugeBox(
                            icon = Icons.Default.Storage,
                            tint = EmeraldTertiary,
                            title = stringResource(R.string.optimizer_storage_box_title),
                            valueText = storageDisplayText,
                            progress = animatedStoragePercent
                        )
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OptimizerGaugeBox(
                            icon = Icons.Default.Memory,
                            tint = CyanPrimary,
                            title = stringResource(R.string.optimizer_ram_box_title),
                            valueText = ramDisplayText,
                            progress = animatedRamPercent,
                            modifier = Modifier.weight(1f)
                        )
                        OptimizerGaugeBox(
                            icon = Icons.Default.Storage,
                            tint = EmeraldTertiary,
                            title = stringResource(R.string.optimizer_storage_box_title),
                            valueText = storageDisplayText,
                            progress = animatedStoragePercent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptimizerGaugeBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    valueText: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(valueText, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = tint,
                trackColor = DarkBorder
            )
        }
    }
}

@Composable
fun OptimizerQuickBoostRow(
    memoryInfo: SystemMemoryInfo?,
    onBoostRam: () -> Unit,
    onCleanCache: () -> Unit
) {
    val cleanCacheText = memoryInfo?.let {
        stringResource(R.string.optimizer_btn_clean_cache_mb, it.cacheSizeMb)
    } ?: stringResource(R.string.optimizer_btn_clean_cache_loading)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 500.dp) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OptimizerActionCard(
                    icon = Icons.Default.RocketLaunch,
                    accent = IndigoSecondary,
                    title = stringResource(R.string.optimizer_ram_booster_title),
                    desc = stringResource(R.string.optimizer_ram_booster_desc),
                    buttonText = stringResource(R.string.optimizer_btn_boost_ram),
                    onClick = onBoostRam
                )
                OptimizerActionCard(
                    icon = Icons.Default.CleaningServices,
                    accent = EmeraldTertiary,
                    title = stringResource(R.string.optimizer_cache_clean_title),
                    desc = stringResource(R.string.optimizer_cache_clean_desc),
                    buttonText = cleanCacheText,
                    onClick = onCleanCache
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OptimizerActionCard(
                    icon = Icons.Default.RocketLaunch,
                    accent = IndigoSecondary,
                    title = stringResource(R.string.optimizer_ram_booster_title),
                    desc = stringResource(R.string.optimizer_ram_booster_desc),
                    buttonText = stringResource(R.string.optimizer_btn_boost_ram),
                    onClick = onBoostRam,
                    modifier = Modifier.weight(1f)
                )
                OptimizerActionCard(
                    icon = Icons.Default.CleaningServices,
                    accent = EmeraldTertiary,
                    title = stringResource(R.string.optimizer_cache_clean_title),
                    desc = stringResource(R.string.optimizer_cache_clean_desc),
                    buttonText = cleanCacheText,
                    onClick = onCleanCache,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OptimizerActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    desc: String,
    buttonText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(desc, color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.fillMaxWidth().dpadFocusable(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun OptimizerFullCleanerCard(onStartCleaner: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = CyanPrimary, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = Color.Black)
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(stringResource(R.string.optimizer_service_title), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(stringResource(R.string.optimizer_service_desc), color = TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = onStartCleaner,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.optimizer_btn_start_cleaner), color = Color.Black, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun OptimizerApkResidualsCard(
    installedApkResiduals: List<HubItemEntity>,
    onDeleteApk: (HubItemEntity) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AccentOrange.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = AccentOrange)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.optimizer_post_action_title),
                    color = AccentOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = stringResource(R.string.optimizer_post_action_desc), color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(14.dp))

            if (installedApkResiduals.isEmpty()) {
                Text(stringResource(R.string.optimizer_no_residuals_msg), color = EmeraldTertiary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            } else {
                installedApkResiduals.forEach { apkItem ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Android, contentDescription = null, tint = EmeraldTertiary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(apkItem.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatFileSize(apkItem.fileSize), color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                        Button(
                            onClick = { onDeleteApk(apkItem) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
                            modifier = Modifier.dpadFocusable()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.optimizer_btn_delete_apk), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
