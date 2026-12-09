package com.oneui.launcher.model

data class HomeItem(
    val id: String,
    val type: Type,
    val pageIndex: Int = 0,
    val cellIndex: Int = 0,
    val packageName: String? = null,
    val activityName: String? = null,
    val folderName: String? = null,
    val folderApps: MutableList<String> = mutableListOf(),
    val widgetId: Int = -1
) {
    enum class Type {
        APP,
        FOLDER,
        WIDGET
    }
}
