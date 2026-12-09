package com.oneui.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oneui.launcher.databinding.ActivityWidgetPickerBinding

class WidgetPickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetPickerBinding
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private var pendingWidgetId = -1

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && pendingWidgetId != -1) {
            returnWidget(pendingWidgetId)
        } else if (pendingWidgetId != -1) {
            appWidgetHost.deleteAppWidgetId(pendingWidgetId)
            pendingWidgetId = -1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWidgetPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, 1024)

        val providers = appWidgetManager.installedProviders
        if (providers.isEmpty()) {
            Toast.makeText(this, R.string.no_widgets, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.rvWidgets.layoutManager = LinearLayoutManager(this)
        binding.rvWidgets.adapter = WidgetAdapter(providers)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun selectWidget(info: AppWidgetProviderInfo) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        val allowed = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
        if (allowed) {
            returnWidget(widgetId)
        } else {
            pendingWidgetId = widgetId
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            bindWidgetLauncher.launch(intent)
        }
    }

    private fun returnWidget(widgetId: Int) {
        val data = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_OK, data)
        finish()
    }

    inner class WidgetAdapter(private val items: List<AppWidgetProviderInfo>) :
        RecyclerView.Adapter<WidgetAdapter.VH>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_widget_preview, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val info = items[position]
            holder.tvLabel.text = info.loadLabel(packageManager)
            holder.tvProvider.text = info.provider.packageName
            val icon = info.loadIcon(this@WidgetPickerActivity, resources.displayMetrics.densityDpi)
            holder.ivIcon.setImageDrawable(icon)
            holder.itemView.setOnClickListener { selectWidget(info) }
        }

        override fun getItemCount(): Int = items.size

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val ivIcon: ImageView = v.findViewById(R.id.ivWidgetIcon)
            val tvLabel: TextView = v.findViewById(R.id.tvWidgetLabel)
            val tvProvider: TextView = v.findViewById(R.id.tvWidgetProvider)
        }
    }
}
