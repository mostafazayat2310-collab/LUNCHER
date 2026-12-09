package com.oneui.launcher.ui

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Process
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.oneui.launcher.R
import com.oneui.launcher.model.AppInfo

object AppOptionsPopup {

    fun show(
        context: Context,
        anchor: View,
        app: AppInfo,
        isOnHome: Boolean,
        onToggleHome: () -> Unit,
        onAppInfo: () -> Unit,
        onHideApp: () -> Unit,
        onUninstall: () -> Unit
    ) {
        val view = LayoutInflater.from(context).inflate(R.layout.popup_app_options, null)
        val popup = PopupWindow(
            view,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = 16f
        }

        val shortcutsContainer = view.findViewById<LinearLayout>(R.id.shortcutsContainer)
        val shortcuts = loadAppShortcuts(context, app.packageName)
        shortcuts.take(3).forEach { shortcut ->
            val tv = TextView(context).apply {
                text = shortcut.shortLabel ?: shortcut.longLabel ?: ""
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(42, 24, 42, 24)
                setOnClickListener {
                    popup.dismiss()
                    launchShortcut(context, shortcut)
                }
            }
            shortcutsContainer.addView(tv)
        }

        val tvToggle = view.findViewById<TextView>(R.id.optToggleHome)
        tvToggle.setText(if (isOnHome) R.string.remove_from_home else R.string.add_to_home)
        tvToggle.setOnClickListener {
            popup.dismiss()
            onToggleHome()
        }

        view.findViewById<TextView>(R.id.optAppInfo).setOnClickListener {
            popup.dismiss()
            onAppInfo()
        }

        view.findViewById<TextView>(R.id.optHideApp).setOnClickListener {
            popup.dismiss()
            onHideApp()
        }

        view.findViewById<TextView>(R.id.optUninstall).setOnClickListener {
            popup.dismiss()
            onUninstall()
        }

        popup.showAsDropDown(anchor, 0, -anchor.height / 2, Gravity.START)
    }

    private fun loadAppShortcuts(context: Context, packageName: String): List<ShortcutInfo> {
        return try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
            if (!launcherApps.hasShortcutHostPermission()) return emptyList()
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            }
            launcherApps.getShortcuts(query, Process.myUserHandle()) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun launchShortcut(context: Context, shortcut: ShortcutInfo) {
        try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
            launcherApps.startShortcut(shortcut, null, null)
        } catch (_: Exception) {
        }
    }
}
