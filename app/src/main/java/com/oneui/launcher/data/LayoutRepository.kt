package com.oneui.launcher.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.HomeItem
import com.oneui.launcher.model.LauncherSettings
import java.util.UUID

class LayoutRepository(context: Context) {
    private val prefs = context.getSharedPreferences("oneui_launcher_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getSettings(): LauncherSettings {
        val json = prefs.getString("settings", null) ?: return LauncherSettings()
        return try {
            gson.fromJson(json, LauncherSettings::class.java) ?: LauncherSettings()
        } catch (_: Exception) {
            LauncherSettings()
        }
    }

    fun saveSettings(settings: LauncherSettings) {
        prefs.edit().putString("settings", gson.toJson(settings)).apply()
    }

    fun getHomeItems(): MutableList<HomeItem> {
        val json = prefs.getString("home_items", null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<HomeItem>>() {}.type
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveHomeItems(items: List<HomeItem>) {
        prefs.edit().putString("home_items", gson.toJson(items)).apply()
    }

    fun getDockItems(): MutableList<HomeItem> {
        val json = prefs.getString("dock_items", null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<HomeItem>>() {}.type
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveDockItems(items: List<HomeItem>) {
        prefs.edit().putString("dock_items", gson.toJson(items)).apply()
    }

    fun getRecentPackages(): List<String> {
        val json = prefs.getString("recent_pkgs", null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordLaunch(packageName: String) {
        val current = getRecentPackages().toMutableList()
        current.remove(packageName)
        current.add(0, packageName)
        val trimmed = current.take(8)
        prefs.edit().putString("recent_pkgs", gson.toJson(trimmed)).apply()
    }

    fun ensureDefaultLayoutIfEmpty(apps: List<AppInfo>) {
        if (prefs.getBoolean("initialized_v1", false)) return
        val dock = mutableListOf<HomeItem>()
        val preferredKeywords = listOf("dialer", "phone", "contacts", "messaging", "mms", "messages", "chrome", "browser", "camera")
        val picked = mutableListOf<AppInfo>()
        for (kw in preferredKeywords) {
            val match = apps.firstOrNull {
                it.packageName.lowercase().contains(kw) && !picked.contains(it)
            }
            if (match != null && picked.size < 4) picked.add(match)
        }
        for (app in apps) {
            if (picked.size >= 4) break
            if (!picked.contains(app)) picked.add(app)
        }
        picked.forEachIndexed { idx, app ->
            dock.add(
                HomeItem(
                    id = UUID.randomUUID().toString(),
                    type = HomeItem.Type.APP,
                    cellIndex = idx,
                    packageName = app.packageName,
                    activityName = app.activityName
                )
            )
        }
        saveDockItems(dock)

        val homeItems = mutableListOf<HomeItem>()
        val remaining = apps.filterNot { picked.contains(it) }.take(8)
        remaining.forEachIndexed { idx, app ->
            homeItems.add(
                HomeItem(
                    id = UUID.randomUUID().toString(),
                    type = HomeItem.Type.APP,
                    pageIndex = 0,
                    cellIndex = idx,
                    packageName = app.packageName,
                    activityName = app.activityName
                )
            )
        }
        saveHomeItems(homeItems)
        prefs.edit().putBoolean("initialized_v1", true).apply()
    }
}
