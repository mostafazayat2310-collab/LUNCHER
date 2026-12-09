package com.oneui.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.oneui.launcher.data.LayoutRepository
import com.oneui.launcher.databinding.ActivitySettingsBinding
import com.oneui.launcher.model.LauncherSettings

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var layoutRepo: LayoutRepository
    private var settings = LauncherSettings()

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        layoutRepo = LayoutRepository(this)
        settings = layoutRepo.getSettings()

        setupSpinners()
        setupSwitches()
        setupButtons()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun setupSpinners() {
        val grids = listOf("4 x 5", "4 x 6", "5 x 5", "5 x 6")
        val gridValues = listOf(4 to 5, 4 to 6, 5 to 5, 5 to 6)

        binding.spinnerHomeGrid.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, grids)
        val homeIdx = gridValues.indexOfFirst { it.first == settings.homeCols && it.second == settings.homeRows }.coerceAtLeast(0)
        binding.spinnerHomeGrid.setSelection(homeIdx)
        binding.spinnerHomeGrid.onItemSelectedListener = simpleSelect { pos ->
            val (c, r) = gridValues[pos]
            settings = settings.copy(homeCols = c, homeRows = r)
            layoutRepo.saveSettings(settings)
        }

        binding.spinnerDrawerGrid.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, grids)
        val drawerIdx = gridValues.indexOfFirst { it.first == settings.drawerCols && it.second == settings.drawerRows }.coerceAtLeast(0)
        binding.spinnerDrawerGrid.setSelection(drawerIdx)
        binding.spinnerDrawerGrid.onItemSelectedListener = simpleSelect { pos ->
            val (c, r) = gridValues[pos]
            settings = settings.copy(drawerCols = c, drawerRows = r)
            layoutRepo.saveSettings(settings)
        }

        val drawerStyles = listOf(getString(R.string.drawer_paged), getString(R.string.drawer_vertical))
        binding.spinnerDrawerStyle.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, drawerStyles)
        binding.spinnerDrawerStyle.setSelection(if (settings.drawerPaged) 0 else 1)
        binding.spinnerDrawerStyle.onItemSelectedListener = simpleSelect { pos ->
            settings = settings.copy(drawerPaged = pos == 0)
            layoutRepo.saveSettings(settings)
        }

        val shapes = listOf("One UI Squircle", "Circle", "Rounded Square", "Original")
        val shapeEnums = LauncherSettings.IconShape.entries
        binding.spinnerIconShape.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, shapes)
        binding.spinnerIconShape.setSelection(shapeEnums.indexOf(settings.iconShape).coerceAtLeast(0))
        binding.spinnerIconShape.onItemSelectedListener = simpleSelect { pos ->
            settings = settings.copy(iconShape = shapeEnums[pos])
            layoutRepo.saveSettings(settings)
        }

        val sizes = listOf("Small (48dp)", "Medium (56dp)", "Large (64dp)")
        val sizeValues = listOf(48, 56, 64)
        binding.spinnerIconSize.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, sizes)
        binding.spinnerIconSize.setSelection(sizeValues.indexOf(settings.iconSizeDp).coerceAtLeast(1))
        binding.spinnerIconSize.onItemSelectedListener = simpleSelect { pos ->
            settings = settings.copy(iconSizeDp = sizeValues[pos])
            layoutRepo.saveSettings(settings)
        }
    }

    private fun setupSwitches() {
        binding.switchSearchBar.isChecked = settings.showSearchBar
        binding.switchSearchBar.setOnCheckedChangeListener { _, isChecked ->
            settings = settings.copy(showSearchBar = isChecked)
            layoutRepo.saveSettings(settings)
        }

        binding.switchSwipeNotif.isChecked = settings.swipeDownNotification
        binding.switchSwipeNotif.setOnCheckedChangeListener { _, isChecked ->
            settings = settings.copy(swipeDownNotification = isChecked)
            layoutRepo.saveSettings(settings)
        }

        binding.switchDoubleTapLock.isChecked = settings.doubleTapLock
        binding.switchDoubleTapLock.setOnCheckedChangeListener { _, isChecked ->
            settings = settings.copy(doubleTapLock = isChecked)
            layoutRepo.saveSettings(settings)
        }

        binding.switchBadges.isChecked = settings.showBadges
        binding.switchBadges.setOnCheckedChangeListener { _, isChecked ->
            settings = settings.copy(showBadges = isChecked)
            layoutRepo.saveSettings(settings)
            if (isChecked) {
                try {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun setupButtons() {
        binding.btnSetDefaultLauncher.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return@setOnClickListener
                }
            }
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (_: Exception) {
            }
        }

        binding.btnHiddenApps.setOnClickListener {
            startActivity(Intent(this, HiddenAppsActivity::class.java))
        }
    }

    private fun simpleSelect(onSelected: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
            onSelected(position)
        }
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}
