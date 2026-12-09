package com.oneui.launcher

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.data.AppRepository
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.data.LayoutRepository
import com.oneui.launcher.databinding.ActivityHiddenAppsBinding
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HiddenAppsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHiddenAppsBinding
    private lateinit var layoutRepo: LayoutRepository
    private lateinit var iconCache: IconCache
    private var settings = LauncherSettings()
    private val selectedHidden = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHiddenAppsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        layoutRepo = LayoutRepository(this)
        iconCache = IconCache(this)
        settings = layoutRepo.getSettings()
        selectedHidden.addAll(settings.hiddenPackages)

        binding.rvHiddenApps.layoutManager = LinearLayoutManager(this)

        lifecycleScope.launch(Dispatchers.IO) {
            val apps = AppRepository(this@HiddenAppsActivity).loadAllInstalledForHideScreen()
            withContext(Dispatchers.Main) {
                binding.rvHiddenApps.adapter = HiddenAdapter(apps)
            }
        }

        binding.btnSaveHiddenApps.setOnClickListener {
            settings = settings.copy(hiddenPackages = selectedHidden)
            layoutRepo.saveSettings(settings)
            finish()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    inner class HiddenAdapter(private val apps: List<AppInfo>) :
        RecyclerView.Adapter<HiddenAdapter.VH>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_hidden_app, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val app = apps[position]
            holder.tvName.text = app.label
            holder.ivIcon.setImageBitmap(iconCache.getIcon(app.packageName, app.activityName, settings.iconShape))
            holder.cb.setOnCheckedChangeListener(null)
            holder.cb.isChecked = selectedHidden.contains(app.packageName)
            holder.itemView.setOnClickListener {
                holder.cb.isChecked = !holder.cb.isChecked
            }
            holder.cb.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selectedHidden.add(app.packageName) else selectedHidden.remove(app.packageName)
            }
        }

        override fun getItemCount(): Int = apps.size

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val ivIcon: ImageView = v.findViewById(R.id.ivHiddenAppIcon)
            val tvName: TextView = v.findViewById(R.id.tvHiddenAppName)
            val cb: CheckBox = v.findViewById(R.id.cbHiddenApp)
        }
    }
}
