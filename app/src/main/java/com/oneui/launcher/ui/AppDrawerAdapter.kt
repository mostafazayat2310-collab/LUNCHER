package com.oneui.launcher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.R
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.LauncherSettings
import com.oneui.launcher.service.LauncherNotificationListener

class AppDrawerAdapter(
    private var apps: List<AppInfo>,
    private val iconCache: IconCache,
    private val settings: LauncherSettings,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (AppInfo, View) -> Unit
) : RecyclerView.Adapter<AppDrawerAdapter.AppViewHolder>() {

    fun updateApps(newApps: List<AppInfo>) {
        apps = newApps
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app_icon, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = apps[position]
        holder.tvLabel.text = app.label

        val sizePx = (settings.iconSizeDp * holder.itemView.resources.displayMetrics.density).toInt()
        if (holder.ivIcon.layoutParams.width != sizePx || holder.ivIcon.layoutParams.height != sizePx) {
            holder.ivIcon.layoutParams.width = sizePx
            holder.ivIcon.layoutParams.height = sizePx
        }

        val bmp = iconCache.getIcon(app.packageName, app.activityName, settings.iconShape)
        if (bmp != null) {
            holder.ivIcon.setImageBitmap(bmp)
        } else {
            holder.ivIcon.setImageResource(R.mipmap.ic_launcher)
        }

        val count = if (settings.showBadges) LauncherNotificationListener.getCount(app.packageName) else 0
        if (count > 0) {
            holder.tvBadge.visibility = View.VISIBLE
            holder.tvBadge.text = if (count > 99) "99+" else count.toString()
        } else {
            holder.tvBadge.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { onAppClick(app, it) }
        holder.itemView.setOnLongClickListener {
            onAppLongClick(app, it)
            true
        }
    }

    override fun getItemCount(): Int = apps.size

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        val tvLabel: TextView = itemView.findViewById(R.id.tvAppLabel)
        val tvBadge: TextView = itemView.findViewById(R.id.tvBadgeCount)
    }
}
