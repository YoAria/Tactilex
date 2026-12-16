package com.tactilex.haptics

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import com.tactilex.haptics.engine.HapticEngine
import com.tactilex.haptics.engine.HapticImpulse
import com.tactilex.haptics.service.HapticLiveService
import com.tactilex.haptics.service.LiveSessionMode
import com.tactilex.haptics.ui.components.FloatingPillNavBar
import com.tactilex.haptics.ui.components.NavTab
import com.tactilex.haptics.ui.screens.CatalogScreen
import com.tactilex.haptics.ui.screens.HomeScreen
import com.tactilex.haptics.ui.screens.LabAndGamesScreen
import com.tactilex.haptics.ui.screens.LabModule
import com.tactilex.haptics.ui.screens.SettingsScreen
import com.tactilex.haptics.ui.screens.SettingsSubPage
import com.tactilex.haptics.ui.theme.AppThemeMode
import com.tactilex.haptics.ui.theme.TactileXTheme

class MainActivity : ComponentActivity() {

    private lateinit var engine: HapticEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        engine = HapticEngine(applicationContext)

        setContent {
            TactileXApp(engine = engine)
        }
    }

    override fun onResume() {
        super.onResume()
        HapticLiveService.updatePromotedStatus(applicationContext)
    }
}

@Composable
fun TactileXApp(engine: HapticEngine) {
    val context = LocalContext.current
    var themeMode by remember { mutableStateOf(AppThemeMode.AMOLED_DYNAMIC) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeLabModule by remember { mutableStateOf<LabModule?>(null) }
    var activeSettingsSub by remember { mutableStateOf<SettingsSubPage?>(null) }
    var pendingLiveMode by remember { mutableStateOf<LiveSessionMode?>(null) }
    var lastImpulse by remember { mutableStateOf<HapticImpulse?>(null) }

    val liveState by HapticLiveService.state.collectAsState()

    LaunchedEffect(engine) {
        engine.impulses.collect { imp ->
            lastImpulse = imp
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val mode = pendingLiveMode
        pendingLiveMode = null
        if (granted && mode != null) {
            HapticLiveService.start(context, mode)
        }
    }

    fun requestNotifAndStart(mode: LiveSessionMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingLiveMode = mode
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        HapticLiveService.start(context, mode)
    }

    val navTabs = remember {
        listOf(
            NavTab("home", "خانه", Icons.Rounded.Home),
            NavTab("catalog", "هپتیک‌ها", Icons.Rounded.Vibration),
            NavTab("lab", "آزمایشگاه", Icons.Rounded.AutoAwesome),
            NavTab("settings", "تنظیمات", Icons.Rounded.Settings)
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        TactileXTheme(themeMode = themeMode) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            engine = engine,
                            lastImpulse = lastImpulse,
                            liveState = liveState,
                            onOpenInspector = {
                                selectedTab = 3
                                activeSettingsSub = SettingsSubPage.HARDWARE
                            },
                            onRequestNotifAndStart = { mode -> requestNotifAndStart(mode) }
                        )
                        1 -> CatalogScreen(engine = engine)
                        2 -> LabAndGamesScreen(
                            engine = engine,
                            activeModule = activeLabModule,
                            onSelectModule = { activeLabModule = it }
                        )
                        3 -> SettingsScreen(
                            engine = engine,
                            themeMode = themeMode,
                            onThemeChange = { themeMode = it },
                            liveState = liveState,
                            activeSubPage = activeSettingsSub,
                            onSelectSubPage = { activeSettingsSub = it }
                        )
                    }

                    // Show Floating Pill Nav Bar when on root tab pages
                    val onRootPage = (selectedTab != 2 || activeLabModule == null) &&
                        (selectedTab != 3 || activeSettingsSub == null)

                    if (onRootPage) {
                        FloatingPillNavBar(
                            tabs = navTabs,
                            selectedIndex = selectedTab,
                            onSelect = { idx ->
                                selectedTab = idx
                                activeLabModule = null
                                activeSettingsSub = null
                                engine.playPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f, "Tab")
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                        )
                    }
                }
            }
        }
    }
}
