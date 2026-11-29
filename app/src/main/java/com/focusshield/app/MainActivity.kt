package com.focusshield.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusshield.app.ui.DashboardScreen
import com.focusshield.app.ui.FocusScreen
import com.focusshield.app.ui.PermissionsHelper
import com.focusshield.app.ui.PermissionsScreen
import com.focusshield.app.ui.SettingsScreen
import com.focusshield.app.ui.theme.FocusShieldTheme
import com.focusshield.app.ui.theme.ShieldBackground
import com.focusshield.app.ui.theme.ShieldGrayMuted
import com.focusshield.app.ui.theme.ShieldSurface
import com.focusshield.app.ui.theme.ShieldWhite
import com.focusshield.app.ui.viewmodel.FocusShieldViewModel

private enum class MainTab(val label: String) {
    DASHBOARD("Bouclier"),
    FOCUS("Focus"),
    SETTINGS("Réglages")
}

class MainActivity : ComponentActivity() {

    private val viewModel: FocusShieldViewModel by viewModels {
        FocusShieldViewModel.Factory(application as FocusShieldApp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            FocusShieldTheme {
                FocusShieldRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun FocusShieldRoot(viewModel: FocusShieldViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionsStatus by remember { mutableStateOf(PermissionsHelper.checkStatus(context)) }
    var showPermissionsScreen by rememberSaveable { mutableStateOf(!permissionsStatus.allGranted) }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsStatus = PermissionsHelper.checkStatus(context)
                viewModel.refreshShieldState()
                viewModel.refreshDetectedReadingApp()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showPermissionsScreen) {
        Scaffold(containerColor = ShieldBackground) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                PermissionsScreen(
                    onContinue = { showPermissionsScreen = false },
                    showContinueAlways = permissionsStatus.allGranted
                )
            }
        }
        return
    }

    val metrics by viewModel.todayMetrics.collectAsStateWithLifecycle()
    val shieldState by viewModel.shieldState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val detectedReadingApp by viewModel.detectedReadingApp.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = ShieldBackground,
        bottomBar = {
            NavigationBar(containerColor = ShieldSurface) {
                MainTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        MainTab.DASHBOARD -> Icons.Outlined.Shield
                        MainTab.FOCUS -> Icons.Outlined.Timer
                        MainTab.SETTINGS -> Icons.Outlined.Settings
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ShieldBackground,
                            selectedTextColor = ShieldWhite,
                            indicatorColor = ShieldWhite,
                            unselectedIconColor = ShieldGrayMuted,
                            unselectedTextColor = ShieldGrayMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                MainTab.DASHBOARD -> DashboardScreen(
                    metrics = metrics,
                    shieldState = shieldState,
                    permissionsStatus = permissionsStatus,
                    onOpenLNReader = { viewModel.launchReadingApp() },
                    onOpenFocusMode = { currentTab = MainTab.FOCUS },
                    onOpenPermissions = { showPermissionsScreen = true },
                    onRefreshState = { viewModel.refreshShieldState() }
                )

                MainTab.FOCUS -> FocusScreen(
                    timerState = focusTimer,
                    onSelectDuration = { viewModel.selectFocusDuration(it) },
                    onStart = { viewModel.startFocusSession() },
                    onAbandon = { viewModel.abandonFocusSession() }
                )

                MainTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    detectedReadingApp = detectedReadingApp,
                    installedApps = installedApps,
                    onLoadInstalledApps = { viewModel.loadInstalledApps() },
                    onSelectReadingPackage = { viewModel.updateCustomReadingPackage(it) },
                    onTestLaunchLNReader = { viewModel.launchReadingApp() },
                    onFrictionChange = { viewModel.updateFrictionDurationSec(it) },
                    onSessionChange = { viewModel.updateSessionDurationMin(it) },
                    onCooldownChange = { viewModel.updateCooldownDurationMin(it) },
                    onOpenPermissions = { showPermissionsScreen = true }
                )
            }
        }
    }
}
