package com.oneui.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.oneui.launcher.data.AppRepository
import com.oneui.launcher.data.IconCache
import com.oneui.launcher.data.LayoutRepository
import com.oneui.launcher.databinding.ActivityMainBinding
import com.oneui.launcher.model.AppInfo
import com.oneui.launcher.model.HomeItem
import com.oneui.launcher.model.LauncherSettings
import com.oneui.launcher.service.LauncherNotificationListener
import com.oneui.launcher.ui.AppDrawerAdapter
import com.oneui.launcher.ui.AppDrawerPagerAdapter
import com.oneui.launcher.ui.AppOptionsPopup
import com.oneui.launcher.ui.FolderDialog
import com.oneui.launcher.ui.HomePagerAdapter
import com.oneui.launcher.util.SystemActionsHelper
import com.oneui.launcher.util.ThemeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appRepo: AppRepository
    private lateinit var layoutRepo: LayoutRepository
    private lateinit var iconCache: IconCache

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var allApps: List<AppInfo> = emptyList()
    private var homeItems: MutableList<HomeItem> = mutableListOf()
    private var dockItems: MutableList<HomeItem> = mutableListOf()
    private var settings: LauncherSettings = LauncherSettings()

    private var isDrawerOpen = false
    private var isEditMode = false
    private var drawerPageCount = 1

    private lateinit var homePagerAdapter: HomePagerAdapter
    private lateinit var gestureDetector: GestureDetector
    private val oneUiInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private val widgetPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
            if (widgetId != -1) {
                val currentPage = binding.homeViewPager.currentItem
                homeItems.removeAll { it.pageIndex == currentPage && it.type == HomeItem.Type.WIDGET }
                homeItems.add(
                    HomeItem(
                        id = UUID.randomUUID().toString(),
                        type = HomeItem.Type.WIDGET,
                        pageIndex = currentPage,
                        widgetId = widgetId
                    )
                )
                layoutRepo.saveHomeItems(homeItems)
                setEditMode(false)
                refreshHomeUI()
            }
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadAppsAndRefresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemInsets()

        appRepo = AppRepository(this)
        layoutRepo = LayoutRepository(this)
        iconCache = IconCache(this)

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, 1024)

        setupGestures()
        setupAdapters()
        setupDrawerControls()
        setupEditModeControls()
        setupBackNavigation()
        registerPackageUpdates()

        LauncherNotificationListener.onBadgesUpdated = {
            runOnUiThread {
                if (settings.showBadges) {
                    refreshHomeUI()
                    refreshDockUI()
                }
            }
        }

        loadAppsAndRefresh()
    }

    private fun setupEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
    }

    private fun applySystemInsets() {
        val dp = resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.homeContainer.setPadding(
                bars.left,
                bars.top + (8 * dp).toInt(),
                bars.right,
                bars.bottom + (6 * dp).toInt()
            )
            binding.appDrawerContainer.setPadding(
                bars.left,
                bars.top + (12 * dp).toInt(),
                bars.right,
                bars.bottom + (12 * dp).toInt()
            )
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            appWidgetHost.startListening()
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            appWidgetHost.stopListening()
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        val updatedSettings = layoutRepo.getSettings()
        if (updatedSettings != settings) {
            settings = updatedSettings
            iconCache.clear()
            loadAppsAndRefresh()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(packageReceiver)
        } catch (_: Exception) {
        }
    }

    private fun registerPackageUpdates() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageReceiver, filter)
        }
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!isDrawerOpen && !isEditMode && settings.doubleTapLock) {
                    SystemActionsHelper.lockScreenOrPrompt(this@MainActivity)
                    return true
                }
                return false
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || isEditMode) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (abs(dy) > abs(dx) * 1.5f && abs(dy) > 100 && abs(velocityY) > 250) {
                    if (dy < 0 && !isDrawerOpen) {
                        openDrawer()
                        return true
                    } else if (dy > 0 && !isDrawerOpen && settings.swipeDownNotification) {
                        SystemActionsHelper.expandNotifications(this@MainActivity)
                        return true
                    } else if (dy > 140 && isDrawerOpen && binding.etSearchApps.text.isEmpty()) {
                        closeDrawer()
                        return true
                    }
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun setupAdapters() {
        homePagerAdapter = HomePagerAdapter(
            pageCount = settings.pageCount,
            items = homeItems,
            allApps = allApps,
            settings = settings,
            iconCache = iconCache,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            isEditMode = isEditMode,
            onAppClick = { app, view -> launchApp(app, view) },
            onAppLongClick = { item, app, view -> showHomeAppMenu(item, app, view) },
            onFolderClick = { folder -> openFolder(folder) },
            onFolderLongClick = { folder, view -> showFolderMenu(folder, view) },
            onEmptyClick = {
                if (isEditMode) setEditMode(false)
            },
            onEmptyLongClick = {
                if (!isDrawerOpen) setEditMode(!isEditMode)
            }
        )

        binding.homeViewPager.offscreenPageLimit = 2
        binding.homeViewPager.adapter = homePagerAdapter
        binding.homeViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updatePageDots(binding.homePageIndicator, settings.pageCount, position)
            }
        })

        binding.drawerViewPager.offscreenPageLimit = 2
        binding.drawerViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updatePageDots(binding.drawerPageIndicator, drawerPageCount, position)
            }
        })
    }

    private fun setupDrawerControls() {
        binding.drawerVerticalRecycler.setHasFixedSize(true)
        binding.drawerVerticalRecycler.setItemViewCacheSize(24)

        binding.etSearchApps.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterDrawerApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnDrawerMenu.setOnClickListener { anchor ->
            val menu = PopupMenu(this, anchor)
            menu.menu.add(0, 1, 0, getString(R.string.sort_alpha))
            menu.menu.add(0, 2, 1, getString(R.string.sort_recent))
            menu.menu.add(0, 3, 2, getString(R.string.hide_apps))
            menu.menu.add(0, 4, 3, getString(R.string.home_settings))
            menu.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> {
                        settings = settings.copy(sortMode = LauncherSettings.SortMode.ALPHA)
                        layoutRepo.saveSettings(settings)
                        loadAppsAndRefresh()
                    }
                    2 -> {
                        settings = settings.copy(sortMode = LauncherSettings.SortMode.RECENT)
                        layoutRepo.saveSettings(settings)
                        loadAppsAndRefresh()
                    }
                    3 -> startActivity(Intent(this, HiddenAppsActivity::class.java))
                    4 -> startActivity(Intent(this, SettingsActivity::class.java))
                }
                true
            }
            menu.show()
        }
    }

    private fun setupEditModeControls() {
        binding.btnDoneEdit.setOnClickListener { setEditMode(false) }
        binding.btnAddPage.setOnClickListener {
            settings = settings.copy(pageCount = (settings.pageCount + 1).coerceAtMost(8))
            layoutRepo.saveSettings(settings)
            refreshHomeUI()
            binding.homeViewPager.setCurrentItem(settings.pageCount - 1, true)
        }
        binding.btnRemovePage.setOnClickListener {
            val current = binding.homeViewPager.currentItem
            val hasItems = homeItems.any { it.pageIndex == current }
            if (!hasItems && settings.pageCount > 1) {
                val updated = homeItems.map {
                    if (it.pageIndex > current) it.copy(pageIndex = it.pageIndex - 1) else it
                }.toMutableList()
                homeItems = updated
                layoutRepo.saveHomeItems(homeItems)
                settings = settings.copy(pageCount = settings.pageCount - 1)
                layoutRepo.saveSettings(settings)
                refreshHomeUI()
            }
        }
        binding.btnEditWallpaper.setOnClickListener {
            setEditMode(false)
            SystemActionsHelper.openWallpaperPicker(this)
        }
        binding.btnEditWidgets.setOnClickListener {
            val intent = Intent(this, WidgetPickerActivity::class.java)
            widgetPickerLauncher.launch(intent)
        }
        binding.btnEditSettings.setOnClickListener {
            setEditMode(false)
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    isDrawerOpen -> closeDrawer()
                    isEditMode -> setEditMode(false)
                    else -> binding.homeViewPager.setCurrentItem(settings.defaultPage, true)
                }
            }
        })
    }

    private fun loadAppsAndRefresh() {
        settings = layoutRepo.getSettings()
        lifecycleScope.launch(Dispatchers.IO) {
            val apps = appRepo.loadLaunchableApps(settings.hiddenPackages, settings.sortMode)
            layoutRepo.ensureDefaultLayoutIfEmpty(apps)
            val loadedHome = layoutRepo.getHomeItems()
            val loadedDock = layoutRepo.getDockItems()
            iconCache.preloadAll(apps, settings.iconShape)

            withContext(Dispatchers.Main) {
                allApps = apps
                homeItems = loadedHome
                dockItems = loadedDock
                refreshHomeUI()
                refreshDockUI()
                refreshDrawerUI()
            }
        }
    }

    private fun refreshHomeUI() {
        homePagerAdapter.updateData(
            newPageCount = settings.pageCount,
            newItems = homeItems,
            newApps = allApps,
            newSettings = settings,
            editMode = isEditMode
        )
        updatePageDots(binding.homePageIndicator, settings.pageCount, binding.homeViewPager.currentItem)
    }

    private fun refreshDockUI() {
        binding.dockContainer.removeAllViews()
        dockItems.take(5).forEach { item ->
            val app = allApps.find { it.packageName == item.packageName && it.activityName == item.activityName }
                ?: allApps.find { it.packageName == item.packageName }
                ?: return@forEach

            val view = LayoutInflater.from(this).inflate(R.layout.item_app_icon, binding.dockContainer, false)
            val ivIcon = view.findViewById<ImageView>(R.id.ivAppIcon)
            val tvLabel = view.findViewById<TextView>(R.id.tvAppLabel)
            val tvBadge = view.findViewById<TextView>(R.id.tvBadgeCount)

            tvLabel.visibility = View.GONE
            val sizePx = (settings.iconSizeDp * resources.displayMetrics.density).toInt()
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

            view.setOnClickListener { launchApp(app, it) }
            view.setOnLongClickListener {
                showDrawerAppMenu(app, it, isOnHome = true, dockItem = item)
                true
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            binding.dockContainer.addView(view, lp)
        }
    }

    private fun refreshDrawerUI() {
        binding.searchBarContainer.visibility = if (settings.showSearchBar) View.VISIBLE else View.GONE
        val query = binding.etSearchApps.text?.toString().orEmpty()
        if (query.isNotEmpty()) {
            filterDrawerApps(query)
            return
        }

        if (settings.drawerPaged) {
            binding.drawerViewPager.visibility = View.VISIBLE
            binding.drawerPageIndicator.visibility = View.VISIBLE
            binding.drawerVerticalRecycler.visibility = View.GONE

            val perPage = (settings.drawerCols * settings.drawerRows).coerceAtLeast(1)
            val pages = allApps.chunked(perPage).ifEmpty { listOf(emptyList()) }
            drawerPageCount = pages.size
            binding.drawerViewPager.adapter = AppDrawerPagerAdapter(
                pages = pages,
                cols = settings.drawerCols,
                iconCache = iconCache,
                settings = settings,
                onAppClick = { app, view -> launchApp(app, view) },
                onAppLongClick = { app, view -> showDrawerAppMenu(app, view, isOnHome = false) }
            )
            updatePageDots(binding.drawerPageIndicator, drawerPageCount, binding.drawerViewPager.currentItem.coerceAtMost(drawerPageCount - 1))
        } else {
            binding.drawerViewPager.visibility = View.GONE
            binding.drawerPageIndicator.visibility = View.GONE
            binding.drawerVerticalRecycler.visibility = View.VISIBLE
            binding.drawerVerticalRecycler.layoutManager = GridLayoutManager(this, settings.drawerCols)
            binding.drawerVerticalRecycler.adapter = AppDrawerAdapter(
                apps = allApps,
                iconCache = iconCache,
                settings = settings,
                onAppClick = { app, view -> launchApp(app, view) },
                onAppLongClick = { app, view -> showDrawerAppMenu(app, view, isOnHome = false) }
            )
        }
    }

    private fun filterDrawerApps(query: String) {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            refreshDrawerUI()
            return
        }
        val filtered = allApps.filter { it.label.lowercase().contains(trimmed) }
        binding.drawerViewPager.visibility = View.GONE
        binding.drawerPageIndicator.visibility = View.GONE
        binding.drawerVerticalRecycler.visibility = View.VISIBLE
        binding.drawerVerticalRecycler.layoutManager = GridLayoutManager(this, settings.drawerCols)
        binding.drawerVerticalRecycler.adapter = AppDrawerAdapter(
            apps = filtered,
            iconCache = iconCache,
            settings = settings,
            onAppClick = { app, view -> launchApp(app, view) },
            onAppLongClick = { app, view -> showDrawerAppMenu(app, view, isOnHome = false) }
        )
    }

    private fun openDrawer() {
        isDrawerOpen = true
        binding.appDrawerContainer.animate().cancel()
        binding.homeContainer.animate().cancel()
        binding.appDrawerContainer.alpha = 0f
        binding.appDrawerContainer.translationY = 96f
        binding.appDrawerContainer.visibility = View.VISIBLE
        binding.appDrawerContainer.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(240)
            .setInterpolator(oneUiInterpolator)
            .withLayer()
            .start()
        binding.homeContainer.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .alpha(0.25f)
            .setDuration(240)
            .setInterpolator(oneUiInterpolator)
            .withLayer()
            .start()
    }

    private fun closeDrawer() {
        isDrawerOpen = false
        binding.etSearchApps.setText("")
        hideKeyboard()
        binding.appDrawerContainer.animate().cancel()
        binding.homeContainer.animate().cancel()
        binding.appDrawerContainer.animate()
            .alpha(0f)
            .translationY(96f)
            .setDuration(200)
            .setInterpolator(oneUiInterpolator)
            .withLayer()
            .withEndAction { binding.appDrawerContainer.visibility = View.GONE }
            .start()
        binding.homeContainer.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(200)
            .setInterpolator(oneUiInterpolator)
            .withLayer()
            .start()
    }

    private fun setEditMode(enabled: Boolean) {
        isEditMode = enabled
        binding.editModeTopBar.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.editModeBottomBar.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.dockContainer.visibility = if (enabled) View.GONE else View.VISIBLE
        refreshHomeUI()
    }

    private fun launchApp(app: AppInfo, anchor: View) {
        ThemeHelper.animateSpringScale(anchor, 0.92f)
        anchor.postDelayed({ ThemeHelper.animateSpringScale(anchor, 1f) }, 90)
        try {
            val intent = packageManager.getLaunchIntentForPackage(app.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                layoutRepo.recordLaunch(app.packageName)
                if (isDrawerOpen) closeDrawer()
            }
        } catch (_: Exception) {
        }
    }

    private fun showHomeAppMenu(item: HomeItem, app: AppInfo, anchor: View) {
        AppOptionsPopup.show(
            context = this,
            anchor = anchor,
            app = app,
            isOnHome = true,
            onToggleHome = {
                homeItems.removeAll { it.id == item.id }
                layoutRepo.saveHomeItems(homeItems)
                refreshHomeUI()
            },
            onAppInfo = { SystemActionsHelper.openAppInfo(this, app.packageName) },
            onHideApp = {
                settings.hiddenPackages.add(app.packageName)
                layoutRepo.saveSettings(settings)
                loadAppsAndRefresh()
            },
            onUninstall = { SystemActionsHelper.uninstallApp(this, app.packageName) }
        )
    }

    private fun showDrawerAppMenu(app: AppInfo, anchor: View, isOnHome: Boolean, dockItem: HomeItem? = null) {
        AppOptionsPopup.show(
            context = this,
            anchor = anchor,
            app = app,
            isOnHome = isOnHome,
            onToggleHome = {
                if (dockItem != null) {
                    dockItems.removeAll { it.id == dockItem.id }
                    layoutRepo.saveDockItems(dockItems)
                    refreshDockUI()
                } else {
                    homeItems.add(
                        HomeItem(
                            id = UUID.randomUUID().toString(),
                            type = HomeItem.Type.APP,
                            pageIndex = binding.homeViewPager.currentItem,
                            packageName = app.packageName,
                            activityName = app.activityName
                        )
                    )
                    layoutRepo.saveHomeItems(homeItems)
                    refreshHomeUI()
                    if (isDrawerOpen) closeDrawer()
                }
            },
            onAppInfo = { SystemActionsHelper.openAppInfo(this, app.packageName) },
            onHideApp = {
                settings.hiddenPackages.add(app.packageName)
                layoutRepo.saveSettings(settings)
                loadAppsAndRefresh()
            },
            onUninstall = { SystemActionsHelper.uninstallApp(this, app.packageName) }
        )
    }

    private fun showFolderMenu(folder: HomeItem, anchor: View) {
        val menu = PopupMenu(this, anchor)
        menu.menu.add(0, 1, 0, getString(R.string.remove_from_home))
        menu.setOnMenuItemClickListener {
            homeItems.removeAll { it.id == folder.id }
            layoutRepo.saveHomeItems(homeItems)
            refreshHomeUI()
            true
        }
        menu.show()
    }

    private fun openFolder(folder: HomeItem) {
        FolderDialog.show(
            context = this,
            folderItem = folder,
            allApps = allApps,
            iconCache = iconCache,
            settings = settings,
            onRename = { newName ->
                val idx = homeItems.indexOfFirst { it.id == folder.id }
                if (idx != -1) {
                    homeItems[idx] = folder.copy(folderName = newName)
                    layoutRepo.saveHomeItems(homeItems)
                    refreshHomeUI()
                }
            },
            onLaunchApp = { app -> launchApp(app, binding.root) },
            onLongPressApp = { app, anchor -> showDrawerAppMenu(app, anchor, isOnHome = false) }
        )
    }

    private fun updatePageDots(container: LinearLayout, total: Int, selected: Int) {
        container.removeAllViews()
        if (total <= 1) return
        val dp = resources.displayMetrics.density
        for (i in 0 until total) {
            val dot = View(this).apply {
                val size = ((if (i == selected) 8 else 6) * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = (4 * dp).toInt()
                    marginEnd = (4 * dp).toInt()
                }
                setBackgroundColor(if (i == selected) Color.WHITE else Color.parseColor("#66FFFFFF"))
            }
            container.addView(dot)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etSearchApps.windowToken, 0)
    }
}
