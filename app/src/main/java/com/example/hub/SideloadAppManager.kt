package com.example.hub

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.model.InstalledAppInfo
import java.io.File

class SideloadAppManager(private val context: Context) {

    fun getInstalledApps(includeSystem: Boolean = false): List<InstalledAppInfo> {
        val pm = context.packageManager
        val apps = mutableListOf<InstalledAppInfo>()

        try {
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
            for (pkg in packages) {
                val appInfo = pkg.applicationInfo ?: continue
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                if (!includeSystem && isSystem) continue

                val pkgName = pkg.packageName
                val tvIntent = pm.getLeanbackLaunchIntentForPackage(pkgName)
                val phoneIntent = pm.getLaunchIntentForPackage(pkgName)
                if (tvIntent == null && phoneIntent == null) continue

                val appName = pm.getApplicationLabel(appInfo).toString()
                val isTvApp = tvIntent != null

                apps.add(
                    InstalledAppInfo(
                        packageName = pkgName,
                        appName = appName,
                        isSystemApp = isSystem,
                        isTvApp = isTvApp,
                        versionName = pkg.versionName ?: "1.0",
                        iconDrawable = pm.getApplicationIcon(appInfo)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return apps.sortedBy { it.appName.lowercase() }
    }

    fun launchApp(packageName: String): Boolean {
        val pm = context.packageManager
        try {
            var intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            if (intent == null) {
                intent = pm.getLaunchIntentForPackage(packageName)
            }
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    sealed class InstallResult {
        data class Started(val packageName: String?) : InstallResult()
        data object PermissionRequired : InstallResult()
        data object FileMissing : InstallResult()
        data object Failed : InstallResult()
    }

    fun canInstallUnknownApps(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun getApkPackageName(apkFile: File): String? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info?.packageName
        } catch (_: Exception) {
            null
        }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun installApk(apkFile: File): InstallResult {
        if (!apkFile.exists()) return InstallResult.FileMissing
        if (!canInstallUnknownApps()) {
            return InstallResult.PermissionRequired
        }
        return try {
            val pkgName = getApkPackageName(apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    getUriForFile(apkFile),
                    "application/vnd.android.package-archive"
                )
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
            InstallResult.Started(pkgName)
        } catch (e: Exception) {
            e.printStackTrace()
            InstallResult.Failed
        }
    }

    private fun getUriForFile(file: File): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } else {
            Uri.fromFile(file)
        }
    }
}
