package com.oneui.launcher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.R
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.LauncherSettings

class AppDrawerPagerAdapter(
    private val pages: List<List<AppInfo>>,
    private val cols: Int,
    private val iconCache: IconCache,
    private val settings: LauncherSettings,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (AppInfo, View) -> Unit
) : RecyclerView.Adapter<AppDrawerPagerAdapter.PageViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_drawer_page, parent, false)
        return PageViewHolder(view)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        val recycler = holder.recyclerView
        recycler.setHasFixedSize(true)
        recycler.setItemViewCacheSize(24)
        recycler.layoutManager = GridLayoutManager(recycler.context, cols)
        recycler.adapter = AppDrawerAdapter(
            apps = pages[position],
            iconCache = iconCache,
            settings = settings,
            onAppClick = onAppClick,
            onAppLongClick = onAppLongClick
        )
    }

    override fun getItemCount(): Int = pages.size

    class PageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val recyclerView: RecyclerView = itemView.findViewById(R.id.drawerPageRecycler)
    }
}
