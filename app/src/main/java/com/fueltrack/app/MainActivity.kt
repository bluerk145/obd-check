package com.fueltrack.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fueltrack.app.bt.BluetoothMonitor
import com.fueltrack.app.data.ObdStatus
import com.fueltrack.app.ui.MainViewModel
import com.fueltrack.app.ui.ObdDashboardScreen
import com.fueltrack.app.ui.ObdDevicesScreen
import com.fueltrack.app.ui.ObdSettingsScreen
import com.fueltrack.app.ui.theme.FuelTrackTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FuelTrackTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }
}

private fun requiredPermissions(): List<String> {
    val list = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= 31) {
        list += Manifest.permission.BLUETOOTH_CONNECT
        list += Manifest.permission.BLUETOOTH_SCAN
    }
    if (Build.VERSION.SDK_INT >= 33) {
        list += "android.permission.POST_NOTIFICATIONS"
    }
    return list
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val vm: MainViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }

    val status by vm.status.collectAsState()
    val readings by vm.readings.collectAsState()
    val obdError by vm.error.collectAsState()
    val maxSpeed by vm.maxSpeed.collectAsState()
    val tripDistance by vm.tripDistance.collectAsState()

    var paired by remember { mutableStateOf(BluetoothMonitor.pairedDevices(context)) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            paired = BluetoothMonitor.pairedDevices(context)
        }
    }

    fun missingPermissions(): List<String> = requiredPermissions().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        val miss = missingPermissions()
        if (miss.isNotEmpty()) launcher.launch(miss.toTypedArray())
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when (tab) {
                            0 -> "OBD 检测"
                            1 -> "设备"
                            else -> "设置"
                        }
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors()
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, null) },
                    label = { Text("仪表盘") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.List, null) },
                    label = { Text("设备") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, null) },
                    label = { Text("设置") }
                )
            }
        }
    ) { pad ->
        androidx.compose.foundation.layout.Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> ObdDashboardScreen(
                    readings = readings,
                    status = status,
                    error = obdError,
                    maxSpeed = maxSpeed,
                    tripDistance = tripDistance,
                    onConnect = {
                        vm.startObd(CoroutineScope(SupervisorJob() + Dispatchers.IO))
                    },
                    onDisconnect = { vm.stopObd() },
                    onResetTrip = { vm.resetTrip() }
                )
                1 -> ObdDevicesScreen(
                    paired = paired,
                    currentAddress = vm.prefs.obdAddress,
                    status = status,
                    onDeviceSelected = { addr, name ->
                        vm.prefs.obdAddress = addr
                        vm.prefs.obdName = name
                        paired = BluetoothMonitor.pairedDevices(context)
                    },
                    onRefresh = {
                        paired = BluetoothMonitor.pairedDevices(context)
                    }
                )
                else -> ObdSettingsScreen(
                    prefs = vm.prefs,
                    onAddressChange = { addr, name ->
                        vm.prefs.obdAddress = addr
                        vm.prefs.obdName = name
                    },
                    onIntervalChange = { ms -> vm.prefs.pollingIntervalMs = ms },
                    onServiceToggle = { on ->
                        vm.prefs.serviceOn = on
                        if (on) {
                            vm.startObd(CoroutineScope(SupervisorJob() + Dispatchers.IO))
                        } else {
                            vm.stopObd()
                        }
                    },
                    onRequestPermissions = {
                        val miss = missingPermissions()
                        if (miss.isEmpty()) {
                            paired = BluetoothMonitor.pairedDevices(context)
                        } else {
                            launcher.launch(miss.toTypedArray())
                        }
                    }
                )
            }
        }
    }

    LaunchedEffect(status) {
        if (status == ObdStatus.DISCONNECTED && tab == 0) {
            // 页面保持，不自动重连
        }
    }
}
