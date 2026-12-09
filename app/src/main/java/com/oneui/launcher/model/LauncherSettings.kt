package com.oneui.launcher.model

data class LauncherSettings(
    val homeCols: Int = 4,
    val homeRows: Int = 5,
    val drawerCols: Int = 4,
    val drawerRows: Int = 5,
    val drawerPaged: Boolean = true,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val iconSizeDp: Int = 56,
    val showBadges: Boolean = true,
    val showSearchBar: Boolean = true,
    val swipeDownNotification: Boolean = true,
    val doubleTapLock: Boolean = true,
    val sortMode: SortMode = SortMode.ALPHA,
    val hiddenPackages: MutableSet<String> = mutableSetOf(),
    val pageCount: Int = 2,
    val defaultPage: Int = 0
) {
    enum class IconShape {
        SQUIRCLE,
        CIRCLE,
        ROUNDED_SQUARE,
        ORIGINAL
    }

    enum class SortMode {
        ALPHA,
        RECENT
    }
}
