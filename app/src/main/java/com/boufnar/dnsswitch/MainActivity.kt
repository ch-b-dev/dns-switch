package com.boufnar.dnsswitch

import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.boufnar.dnsswitch.setup.ShizukuSetup
import com.boufnar.dnsswitch.tile.DnsTileService
import com.boufnar.dnsswitch.ui.AppsScreen
import com.boufnar.dnsswitch.ui.DnsTheme
import com.boufnar.dnsswitch.ui.HomeScreen
import com.boufnar.dnsswitch.ui.SetupScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SOURCE_CODE = "https://github.com/ch-b-dev/dns-switch"

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Android doesn't announce a grant made with adb, so keep looking while visible
                while (true) {
                    viewModel.checkPermission()
                    delay(1_000)
                }
            }
        }
        setContent {
            DnsTheme {
                val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
                val home by viewModel.home.collectAsStateWithLifecycle()
                val canWatch by viewModel.canWatch.collectAsStateWithLifecycle()
                var choosingApps by rememberSaveable { mutableStateOf(false) }
                if (hasPermission && choosingApps) {
                    val apps by viewModel.apps.collectAsStateWithLifecycle()
                    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
                    val granting by viewModel.granting.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { viewModel.loadApps() }
                    BackHandler { choosingApps = false }
                    AppsScreen(
                        apps = apps,
                        chosen = home?.preferences?.offInApps.orEmpty(),
                        canWatch = canWatch,
                        shizuku = shizuku,
                        granting = granting,
                        messages = viewModel.messages,
                        loadIcon = viewModel::loadIcon,
                        onChoose = viewModel::setOffInApp,
                        onAllow = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), R.string.cannot_open_settings) },
                        onAppInfo = {
                            open(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()),
                                R.string.cannot_open_settings
                            )
                        },
                        onAllowRestricted = viewModel::allowRestrictedWithShizuku,
                        onOpenShizuku = ::openShizuku,
                        onGetShizuku = ::getShizuku,
                        onBack = { choosingApps = false }
                    )
                } else if (hasPermission) {
                    val update by viewModel.update.collectAsStateWithLifecycle()
                    home?.let { state ->
                        HomeScreen(
                            state = state,
                            messages = viewModel.messages,
                            onSwitch = viewModel::setOn,
                            onSelect = viewModel::select,
                            onSave = viewModel::saveCustom,
                            onDelete = viewModel::deleteCustom,
                            onCycleChange = viewModel::setCycleThroughAutomatic,
                            canWatch = canWatch,
                            onChooseApps = { choosingApps = true },
                            update = update,
                            onUpdate = viewModel::update,
                            onAutoUpdateChange = viewModel::setAutoUpdate,
                            onSourceCode = { open(Intent(Intent.ACTION_VIEW, SOURCE_CODE.toUri())) },
                            onAddTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ::addTile else null
                        )
                    }
                } else {
                    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
                    val granting by viewModel.granting.collectAsStateWithLifecycle()
                    SetupScreen(
                        packageName = packageName,
                        shizuku = shizuku,
                        granting = granting,
                        messages = viewModel.messages,
                        onGrant = viewModel::grantWithShizuku,
                        onOpenShizuku = ::openShizuku,
                        onGetShizuku = ::getShizuku
                    )
                }
            }
        }
    }

    private fun openShizuku() {
        viewModel.shizukuIntent()?.let { open(it) }
    }

    private fun getShizuku() = open(Intent(Intent.ACTION_VIEW, ShizukuSetup.WEBSITE.toUri()))

    private fun open(intent: Intent, @StringRes error: Int = R.string.no_browser) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.showMessage(error)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun addTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, DnsTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_tile),
            mainExecutor
        ) { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> viewModel.showMessage(R.string.tile_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                    viewModel.showMessage(R.string.tile_already_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> viewModel.showMessage(R.string.tile_add_failed)
            }
        }
    }
}
