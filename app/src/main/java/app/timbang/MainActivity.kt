package app.timbang

import kotlinx.coroutines.launch
import app.timbang.reminder.ReminderWorker
import androidx.lifecycle.lifecycleScope
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.timbang.backup.BackupWorker
import app.timbang.ble.ScaleScanner
import app.timbang.ui.DashboardScreen
import app.timbang.ui.HistoryScreen
import app.timbang.ui.MainViewModel
import app.timbang.ui.SettingsScreen
import app.timbang.ui.SetupScreen
import app.timbang.ui.TimbangTheme
import app.timbang.ui.hasBlePermissions

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = applicationContext
                val hc = Graph.healthConnect(app)
                val scanner = ScaleScanner(app)
                MainViewModel(
                    repo = Graph.repo(app),
                    packets = scanner::listen,
                    syncHealthConnect = hc::syncPending,
                    backupNow = { BackupWorker.backupNow(app) },
                    backupAndCheck = { Graph.backups(app).backup() },
                    peekBackup = { Graph.backups(app).peek() },
                    deleteFromHealthConnect = hc::deleteFor,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BackupWorker.scheduleDaily(this)
        lifecycleScope.launch { ReminderWorker.schedule(applicationContext) }
        setContent { TimbangTheme { App(vm) } }
    }

    override fun onResume() {
        super.onResume()
        vm.syncNow() // retry Health Connect writes that failed before
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { Graph.water(applicationContext).pushPending() } }
    }
}

@Composable
private fun App(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var setupDone by rememberSaveable { mutableStateOf(false) }
    if (!state.loaded) return

    val needsSetup = state.scaleAddress == null || state.people.isEmpty() || !hasBlePermissions(context)
    if (needsSetup && !setupDone || state.scaleAddress == null) {
        Scaffold { pad ->
            Box(Modifier.padding(pad)) { SetupScreen(state, vm, onDone = { setupDone = true }) }
        }
        return
    }

    // Listen only while the dashboard is on screen and the app is in front.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (tab == 0 && hasBlePermissions(context)) {
        LaunchedEffect(state.scaleAddress) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.listen() }
        }
    }

    Scaffold(
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        bottomBar = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.HorizontalDivider(color = app.timbang.ui.Hairline)
                NavigationBar(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface) {
                    val itemColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                        selectedIconColor = app.timbang.ui.IndigoDeep,
                        selectedTextColor = app.timbang.ui.IndigoDeep,
                        indicatorColor = app.timbang.ui.IndigoSubdued.copy(alpha = 0.45f),
                        unselectedIconColor = app.timbang.ui.Muted,
                        unselectedTextColor = app.timbang.ui.Muted,
                    )
                    listOf(
                        "Dashboard" to Icons.Filled.Home,
                        "History" to Icons.AutoMirrored.Filled.List,
                        "Settings" to Icons.Filled.Settings,
                    ).forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            colors = itemColors,
                            icon = { Icon(icon, contentDescription = null) }, label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> DashboardScreen(state, vm.today(), vm)
                1 -> HistoryScreen(state, vm)
                else -> SettingsScreen(state, vm)
            }
        }
    }
}
