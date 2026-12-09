package com.oneui.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.LauncherSettings

class AppRepository(private val context: Context) {

    fun loadLaunchableApps(
        hiddenPackages: Set<String> = emptySet(),
        sortMode: LauncherSettings.SortMode = LauncherSettings.SortMode.ALPHA
    ): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPkg = context.packageName
        val list = resolveInfos.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            val act = ri.activityInfo?.name ?: return@mapNotNull null
            if (pkg == myPkg || hiddenPackages.contains(pkg)) return@mapNotNull null
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val installTime = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).firstInstallTime
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                }
            } catch (_: Exception) {
                0L
            }
            AppInfo(label = label, packageName = pkg, activityName = act, installTime = installTime)
        }.distinctBy { it.uniqueKey }

        return when (sortMode) {
            LauncherSettings.SortMode.ALPHA -> list.sortedBy { it.label.lowercase() }
            LauncherSettings.SortMode.RECENT -> list.sortedByDescending { it.installTime }
        }
    }

    fun loadAllInstalledForHideScreen(): List<AppInfo> = loadLaunchableApps(emptySet(), LauncherSettings.SortMode.ALPHA)
}
