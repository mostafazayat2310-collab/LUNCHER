package com.oneui.launcher.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.R
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.HomeItem
import com.oneui.launcher.model.LauncherSettings

object FolderDialog {

    fun show(
        context: Context,
        folderItem: HomeItem,
        allApps: List<AppInfo>,
        iconCache: IconCache,
        settings: LauncherSettings,
        onRename: (String) -> Unit,
        onLaunchApp: (AppInfo) -> Unit,
        onLongPressApp: (AppInfo, View) -> Unit
    ) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_folder, null)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val etName = view.findViewById<EditText>(R.id.etFolderName)
        val recycler = view.findViewById<RecyclerView>(R.id.folderAppsRecycler)

        etName.setText(folderItem.folderName ?: context.getString(R.string.folder_default_name))
        etName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onRename(etName.text.toString().trim().ifEmpty { context.getString(R.string.folder_default_name) })
                etName.clearFocus()
                true
            } else false
        }

        val folderApps = folderItem.folderApps.mapNotNull { key ->
            allApps.find { it.uniqueKey == key || it.packageName == key }
        }

        recycler.layoutManager = GridLayoutManager(context, 3)
        recycler.adapter = AppDrawerAdapter(
            apps = folderApps,
            iconCache = iconCache,
            settings = settings,
            onAppClick = { app, _ ->
                dialog.dismiss()
                onLaunchApp(app)
            },
            onAppLongClick = { app, anchor ->
                dialog.dismiss()
                onLongPressApp(app, anchor)
            }
        )

        dialog.setOnDismissListener {
            val newName = etName.text.toString().trim()
            if (newName.isNotEmpty() && newName != folderItem.folderName) {
                onRename(newName)
            }
        }
        dialog.show()
    }
}
