package com.oneui.launcher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.R
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.HomeItem
import com.oneui.launcher.model.LauncherSettings
import com.oneui.launcher.service.LauncherNotificationListener

class HomePagerAdapter(
    private var pageCount: Int,
    private var items: List<HomeItem>,
    private var allApps: List<AppInfo>,
    private var settings: LauncherSettings,
    private val iconCache: IconCache,
    private val appWidgetHost: AppWidgetHost,
    private val appWidgetManager: AppWidgetManager,
    private var isEditMode: Boolean,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (HomeItem, AppInfo, View) -> Unit,
    private val onFolderClick: (HomeItem) -> Unit,
    private val onFolderLongClick: (HomeItem, View) -> Unit,
    private val onEmptyClick: () -> Unit,
    private val onEmptyLongClick: () -> Unit
) : RecyclerView.Adapter<HomePagerAdapter.HomePageViewHolder>() {

    fun updateData(
        newPageCount: Int,
        newItems: List<HomeItem>,
        newApps: List<AppInfo>,
        newSettings: LauncherSettings,
        editMode: Boolean
    ) {
        pageCount = newPageCount
        items = newItems
        allApps = newApps
        settings = newSettings
        isEditMode = editMode
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HomePageViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_home_page, parent, false)
        return HomePageViewHolder(view)
    }

    override fun onBindViewHolder(holder: HomePageViewHolder, position: Int) {
        val context = holder.itemView.context
        if (isEditMode) {
            holder.itemView.setBackgroundResource(R.drawable.bg_page_edit_card)
            holder.itemView.scaleX = 0.92f
            holder.itemView.scaleY = 0.92f
        } else {
            holder.itemView.background = null
            holder.itemView.scaleX = 1f
            holder.itemView.scaleY = 1f
        }

        holder.itemView.setOnClickListener { onEmptyClick() }
        holder.itemView.setOnLongClickListener {
            onEmptyLongClick()
            true
        }

        holder.widgetSlot.removeAllViews()
        val pageWidget = items.firstOrNull { it.pageIndex == position && it.type == HomeItem.Type.WIDGET }
        if (pageWidget != null && pageWidget.widgetId != -1) {
            val info = appWidgetManager.getAppWidgetInfo(pageWidget.widgetId)
            if (info != null) {
                val hostView = appWidgetHost.createView(context, pageWidget.widgetId, info)
                hostView.setAppWidget(pageWidget.widgetId, info)
                holder.widgetSlot.addView(hostView)
            }
        } else if (position == 0) {
            val clockView = LayoutInflater.from(context).inflate(R.layout.view_oneui_clock_widget, holder.widgetSlot, false)
            holder.widgetSlot.addView(clockView)
        }

        val grid = holder.gridLayout
        grid.removeAllViews()
        val cols = settings.homeCols
        val rows = if (position == 0 || pageWidget != null) (settings.homeRows - 1).coerceAtLeast(3) else settings.homeRows
        grid.columnCount = cols
        grid.rowCount = rows

        val pageItems = items.filter { it.pageIndex == position && it.type != HomeItem.Type.WIDGET }
        val maxSlots = cols * rows

        for (slot in 0 until maxSlots) {
            val item = pageItems.getOrNull(slot)
            val cellView = if (item == null) {
                View(context).apply {
                    setOnClickListener { onEmptyClick() }
                    setOnLongClickListener {
                        onEmptyLongClick()
                        true
                    }
                }
            } else if (item.type == HomeItem.Type.FOLDER) {
                createFolderView(grid, item)
            } else {
                val app = allApps.find { it.packageName == item.packageName && it.activityName == item.activityName }
                    ?: allApps.find { it.packageName == item.packageName }
                if (app != null) createAppView(grid, item, app) else View(context)
            }

            val params = GridLayout.LayoutParams(
                GridLayout.spec(slot / cols, 1f),
                GridLayout.spec(slot % cols, 1f)
            ).apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
            }
            grid.addView(cellView, params)
        }
    }

    private fun createAppView(parent: ViewGroup, item: HomeItem, app: AppInfo): View {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app_icon, parent, false)
        val ivIcon = view.findViewById<ImageView>(R.id.ivAppIcon)
        val tvLabel = view.findViewById<TextView>(R.id.tvAppLabel)
        val tvBadge = view.findViewById<TextView>(R.id.tvBadgeCount)

        tvLabel.text = app.label
        val sizePx = (settings.iconSizeDp * view.resources.displayMetrics.density).toInt()
        ivIcon.layoutParams.width = sizePx
        ivIcon.layoutParams.height = sizePx
        ivIcon.setImageBitmap(iconCache.getIcon(app.packageName, app.activityName, settings.iconShape))

        val count = if (settings.showBadges) LauncherNotificationListener.getCount(app.packageName) else 0
        if (count > 0) {
            tvBadge.visibility = View.VISIBLE
            tvBadge.text = if (count > 99) "99+" else count.toString()
        } else {
            tvBadge.visibility = View.GONE
        }

        view.setOnClickListener { onAppClick(app, it) }
        view.setOnLongClickListener {
            onAppLongClick(item, app, it)
            true
        }
        return view
    }

    private fun createFolderView(parent: ViewGroup, item: HomeItem): View {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_folder_icon, parent, false)
        val previewGrid = view.findViewById<GridLayout>(R.id.folderPreviewGrid)
        val tvLabel = view.findViewById<TextView>(R.id.tvFolderLabel)

        tvLabel.text = item.folderName ?: parent.context.getString(R.string.folder_default_name)
        previewGrid.removeAllViews()

        item.folderApps.take(9).forEach { key ->
            val app = allApps.find { it.uniqueKey == key || it.packageName == key }
            if (app != null) {
                val miniIcon = ImageView(parent.context).apply {
                    setImageBitmap(iconCache.getIcon(app.packageName, app.activityName, settings.iconShape))
                    setPadding(2, 2, 2, 2)
                }
                val lp = GridLayout.LayoutParams().apply {
                    width = (13 * parent.resources.displayMetrics.density).toInt()
                    height = (13 * parent.resources.displayMetrics.density).toInt()
                }
                previewGrid.addView(miniIcon, lp)
            }
        }

        view.setOnClickListener { onFolderClick(item) }
        view.setOnLongClickListener {
            onFolderLongClick(item, it)
            true
        }
        return view
    }

    override fun getItemCount(): Int = pageCount

    class HomePageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val widgetSlot: FrameLayout = itemView.findViewById(R.id.widgetSlotContainer)
        val gridLayout: GridLayout = itemView.findViewById(R.id.homeGridLayout)
    }
}
