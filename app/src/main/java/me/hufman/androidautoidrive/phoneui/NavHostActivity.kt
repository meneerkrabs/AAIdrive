package me.hufman.androidautoidrive.phoneui

import android.content.Intent
import android.os.Bundle
import android.view.MenuInflater
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.Observer
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.navigation.NavigationView
import me.hufman.androidautoidrive.*
import me.hufman.androidautoidrive.databinding.NavHeaderBinding
import me.hufman.androidautoidrive.phoneui.viewmodels.ConnectionStatusModel
import me.hufman.androidautoidrive.phoneui.viewmodels.viewModels
import me.hufman.androidautoidrive.projection.MapProjectionService
import me.hufman.androidautoidrive.road.RoadService
import me.hufman.androidautoidrive.updates.DriveUpdates
import me.hufman.androidautoidrive.updates.UpdateAsset

class NavHostActivity: AppCompatActivity() {

	private val connectionViewModel by viewModels<ConnectionStatusModel> { ConnectionStatusModel.Factory(this.applicationContext) }

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		AppSettings.loadSettings(this)
		if (AppSettings[AppSettings.KEYS.ENABLED_ANALYTICS].toBoolean()) {
			Analytics.init(this)
		}
		CarInformation.loadCache(MutableAppSettingsReceiver(applicationContext))

		if (!AppSettings[AppSettings.KEYS.FIRST_START_DONE].toBoolean()) {
			val intent = Intent(this, WelcomeActivity::class.java)
			startActivity(intent)
			finish()
			return
		}

		setContentView(R.layout.activity_navhost)
		val navToolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.nav_toolbar)
		val navView = findViewById<NavigationView>(R.id.nav_view)
		setSupportActionBar(navToolbar)

		// Set each of the menu entries as a top level destination
		val navMenu = PopupMenu(this, null).menu.also {
			MenuInflater(this).inflate(R.menu.menu_main, it)
		}
		val drawerLayout = findViewById<View>(R.id.drawer_layout) as? DrawerLayout
		val appBarConfig = AppBarConfiguration(navMenu, drawerLayout)
		val navController = findNavController(R.id.nav_host_fragment)
		setupActionBarWithNavController(navController, appBarConfig)        // title updater
		navToolbar.setupWithNavController(navController, appBarConfig)     // hamburger click handler
		navView.setupWithNavController(navController)                      // nav menu click handler

		setupNavHeader()

		setupNavMenu()

		drawerLayout?.post { drawerLayout.openDrawer(GravityCompat.START) }
		navController.addOnDestinationChangedListener { _, destination, _ ->
			if (destination.id != R.id.nav_overview) closeUpdateOffer()
			if (destination.id != R.id.nav_settings) requestedUpdate = null
		}
		updates.state.observe(this) { refreshUpdateOffer() }
		connectionViewModel.isCarConnected.observe(this) { if (it || CarInformation.isConnected) interruptUpdate() }
		connectionViewModel.isBtConnected.observe(this) { if (it) interruptUpdate() }
		RoadService.ui.observe(this) { if (RoadService.active) interruptUpdate() }
		if (android.os.Build.VERSION.SDK_INT >= 34) {
			MapProjectionService.active.observe(this) { if (it) interruptUpdate() }
		}
	}

	internal val updates by viewModels<DriveUpdates>()
	internal val vehicleConnected: Boolean
		get() = CarInformation.isConnected || connectionViewModel.isCarConnected.value == true ||
				connectionViewModel.isBtConnected.value == true || connectionViewModel.connection.isBTConnected

	private var awaitingOffer = false
	private var offerDialog: AlertDialog? = null
	private var displayedAsset: UpdateAsset? = null
	private var requestedUpdate: UpdateAsset? = null
	internal val updateBlocked: Boolean
		get() = vehicleConnected || RoadService.active ||
				(android.os.Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value == true)

	private fun interruptUpdate() {
		requestedUpdate = null
		closeUpdateOffer()
	}

	private fun closeUpdateOffer() {
		awaitingOffer = false
		displayedAsset = null
		offerDialog?.dismiss()
		offerDialog = null
	}

	private fun refreshUpdateOffer() {
		if (!awaitingOffer && offerDialog == null) return
		if (isFinishing || isDestroyed || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
		val nav = findNavController(R.id.nav_host_fragment)
		if (updateBlocked || nav.currentDestination?.id != R.id.nav_overview || supportFragmentManager.isStateSaved) {
			closeUpdateOffer()
			return
		}
		val asset = updates.offer(connected = false, foreground = true)
		if (offerDialog != null) {
			if (asset !== displayedAsset) closeUpdateOffer()
			return
		}
		if (!hasWindowFocus() || updates.state.value?.busy == true) return
		// One opportunity per foreground entry. Later disconnection must not bring the dialog back.
		awaitingOffer = false
		if (asset == null) return
		displayedAsset = asset
		offerDialog = AlertDialog.Builder(this)
			.setTitle(getString(R.string.update_prompt_title, asset.version))
			.setMessage(R.string.update_prompt_message)
			.setNegativeButton(R.string.update_later) { _, _ -> updates.remindTomorrow(asset) }
			.setOnCancelListener { updates.remindTomorrow(asset) }
			.setPositiveButton(R.string.update_now) { _, _ ->
				if (offerDialog == null || displayedAsset !== asset || isFinishing || isDestroyed || supportFragmentManager.isStateSaved ||
					nav.currentDestination?.id != R.id.nav_overview ||
					updates.offer(updateBlocked, lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) !== asset) {
					return@setPositiveButton
				}
				updates.remindTomorrow(asset)
				requestedUpdate = asset
				findViewById<DrawerLayout>(R.id.drawer_layout)?.closeDrawers()
				nav.navigate(R.id.nav_settings)
			}
			.setOnDismissListener {
				if (it === offerDialog) {
					offerDialog = null
					displayedAsset = null
				}
			}
			.show()
	}

	// Only a tap in this foreground activity can authorize the hand-off. Never persist it.
	internal fun takeUpdateRequest(): Boolean {
		val requested = requestedUpdate ?: return false
		requestedUpdate = null
		val state = updates.state.value ?: return false
		return !isFinishing && !updateBlocked && updates.automatic && !state.busy && state.asset === requested
	}

	override fun onPostResume() {
		super.onPostResume()
		refreshUpdateOffer()
	}

	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		if (hasFocus) refreshUpdateOffer()
	}

	override fun onResume() {
		super.onResume()

		startService()
		if (!isFinishing) {
			awaitingOffer = updates.automatic && !updateBlocked
			updates.check(vehicleConnected)
		}
	}

	fun setupNavHeader() {
		val navView = findViewById<NavigationView>(R.id.nav_view)
		val binding = NavHeaderBinding.inflate(layoutInflater, navView, false)
		binding.lifecycleOwner = this
		binding.viewModel = connectionViewModel
		navView.removeHeaderView(navView.getHeaderView(0))
		navView.addHeaderView(binding.root)

		val paneConnectionStatus = navView.getHeaderView(0).findViewById<View>(R.id.paneConnectionStatus)
		paneConnectionStatus.setOnClickListener {
			findNavController(R.id.nav_host_fragment).navigate(R.id.nav_connection)
			val drawerLayout = findViewById<DrawerLayout>(R.id.drawer_layout)
			drawerLayout?.closeDrawer(GravityCompat.START)
		}
	}

	fun setupNavMenu() {
		val themeAttrs = obtainStyledAttributes(R.style.optionMapVisible, arrayOf(android.R.attr.visibility).toIntArray())
		val mapVisibility = themeAttrs.getInt(0, 0)
		themeAttrs.recycle()
		val navView = findViewById<NavigationView>(R.id.nav_view)
		navView.menu.findItem(R.id.nav_maps).isVisible = mapVisibility == View.VISIBLE

		val advancedSetting = BooleanLiveSetting(this, AppSettings.KEYS.SHOW_ADVANCED_SETTINGS)
		advancedSetting.observe(this, Observer {
			navView.menu.findItem(R.id.nav_connection).isVisible = it
		})
	}

	fun startService() {
		try {
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
				// this is a clear signal of car connection, we can confidently startForeground
				this.startForegroundService(Intent(this, MainService::class.java).setAction(MainService.ACTION_START))
			} else {
				this.startService(Intent(this, MainService::class.java).setAction(MainService.ACTION_START))
			}
		} catch (e: IllegalStateException) {
			// Android Oreo strenuously objects to starting the service if the activity isn't visible
			// for example, when Android Studio tries to start the Activity with the screen off
		}
	}

	override fun onPause() {
		interruptUpdate()
		super.onPause()
		// stop animations in the nav header
		connectionViewModel.onPause()
	}
}