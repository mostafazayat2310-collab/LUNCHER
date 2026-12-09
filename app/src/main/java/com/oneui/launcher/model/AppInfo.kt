package com.oneui.launcher.model

import android.content.ComponentName

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val installTime: Long = 0L
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)

    val uniqueKey: String
        get() = "$packageName/$activityName"
}
