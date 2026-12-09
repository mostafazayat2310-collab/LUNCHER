package com.oneui.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.LruCache
import com.oneui.launcher.model.LauncherSettings
import com.oneui.launcher.util.SquircleIconHelper

class IconCache(private val context: Context) {
    private val cache: LruCache<String, Bitmap>

    init {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
        val cacheSizeKb = maxMemoryKb / 8
        cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    fun getIcon(
        packageName: String,
        activityName: String,
        shape: LauncherSettings.IconShape
    ): Bitmap? {
        val key = "$packageName/$activityName/${shape.name}"
        cache.get(key)?.let { return it }

        return try {
            val pm = context.packageManager
            val drawable = pm.getActivityIcon(ComponentName(packageName, activityName))
            val bitmap = SquircleIconHelper.renderIcon(context, drawable, shape)
            cache.put(key, bitmap)
            bitmap
        } catch (e: PackageManager.NameNotFoundException) {
            try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = SquircleIconHelper.renderIcon(context, drawable, shape)
                cache.put(key, bitmap)
                bitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    fun preloadAll(
        apps: List<com.oneui.launcher.model.AppInfo>,
        shape: LauncherSettings.IconShape
    ) {
        for (app in apps) {
            getIcon(app.packageName, app.activityName, shape)
        }
    }

    fun clear() {
        cache.evictAll()
    }
}
