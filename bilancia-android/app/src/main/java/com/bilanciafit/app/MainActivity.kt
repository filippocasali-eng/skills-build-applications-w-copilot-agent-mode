package com.bilanciafit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bilanciafit.app.ui.BilanciaTheme
import com.bilanciafit.app.ui.HistoryScreen
import com.bilanciafit.app.ui.HomeScreen
import com.bilanciafit.app.ui.OnboardingScreen
import com.bilanciafit.app.ui.SettingsScreen
import com.bilanciafit.app.ui.TrendsScreen
import com.bilanciafit.app.ui.WeighScreen
import com.bilanciafit.engine.Metric

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Oggi", Icons.Filled.Home),
    WEIGH("Pesati", Icons.Filled.MonitorWeight),
    TRENDS("Andamento", Icons.Filled.ShowChart),
    HISTORY("Storico", Icons.Filled.ViewList),
    MORE("Altro", Icons.Filled.MoreHoriz),
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            BilanciaTheme(settings.theme) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App(vm) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Watch for the saved scale while the app is open: stepping on it is enough to record a weighing.
        if (vm.ble.hasPermissions() && vm.settings.value.deviceAddress != null) vm.connect()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.ble.stop()
    }
}

@Composable
fun App(vm: MainViewModel) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var trendMetric by rememberSaveable { mutableStateOf(Metric.WEIGHT) }

    LaunchedEffect(Unit) { vm.events.collect { snack.showSnackbar(it) } }

    val ps = profiles ?: return
    if (ps.isEmpty()) { OnboardingScreen(vm); return }

    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("tab_${t.name}"),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                when (t) {
                    Tab.HOME -> HomeScreen(vm, onWeigh = { tab = Tab.WEIGH }, onTrend = { trendMetric = it; tab = Tab.TRENDS })
                    Tab.WEIGH -> WeighScreen(vm, onDone = { tab = Tab.HOME })
                    Tab.TRENDS -> TrendsScreen(vm, trendMetric) { trendMetric = it }
                    Tab.HISTORY -> HistoryScreen(vm, snack)
                    Tab.MORE -> SettingsScreen(vm)
                }
            }
        }
    }
}
