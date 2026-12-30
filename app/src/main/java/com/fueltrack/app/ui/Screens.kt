package com.fueltrack.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.app.data.ObdPid
import com.fueltrack.app.data.ObdPids
import com.fueltrack.app.data.ObdReading
import com.fueltrack.app.data.ObdStatus
import com.fueltrack.app.data.Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun d(v: Double?, n: Int = 1): String =
    if (v == null) "—" else "%.${n}f".format(v)

fun tsToText(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

// ---------------- Dashboard: OBD 仪表盘 ----------------

@Composable
fun ObdDashboardScreen(
    readings: List<ObdReading>,
    status: ObdStatus,
    error: String?,
    maxSpeed: Double,
    tripDistance: Double,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onResetTrip: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // 状态卡
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when (status) {
                        ObdStatus.CONNECTED -> Color(0xFFE8F5E9)
                        ObdStatus.CONNECTING -> Color(0xFFF3E5F5)
                        ObdStatus.ERROR -> Color(0xFFFFEBEE)
                        else -> Color(0xFFFFFFFF)
                    }
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("OBD 检测", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when (status) {
                                    ObdStatus.CONNECTED -> "已连接"
                                    ObdStatus.CONNECTING -> "连接中…"
                                    ObdStatus.ERROR -> "连接失败"
                                    ObdStatus.DISCONNECTED -> "未连接"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when (status) {
                                    ObdStatus.CONNECTED -> Color(0xFF2E7D32)
                                    ObdStatus.CONNECTING -> Color(0xFF7B1FA2)
                                    ObdStatus.ERROR -> Color(0xFFC62828)
                                    else -> Color.Gray
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status != ObdStatus.CONNECTED) {
                                OutlinedButton(onClick = onConnect) {
                                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("连接")
                                }
                            } else {
                                OutlinedButton(onClick = onDisconnect) {
                                    Icon(Icons.Filled.Close, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("断开")
                                }
                            }
                            OutlinedButton(onClick = onResetTrip) {
                                Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("重置行程")
                            }
                        }
                    }
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC62828))
                    }
                }
            }
        }

        item {
            // 大仪表：转速 + 车速
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        GaugeCard("转速", readingsByPid(readings, "010C"), "rpm", maxSpeed.toInt())
                        GaugeCard("车速", readingsByPid(readings, "010D"), "km/h", 220)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricCard("水温", readingsByPid(readings, "0105"), "℃")
                        MetricCard("油位 %", readingsByPid(readings, "012F"), "%")
                    }
                }
            }
        }

        item {
            Text("全部读数", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        items(readings) { r ->
            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.Medium)
                        Text("${r.pid} · 更新 ${tsToText(r.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            if (r.value == null) "—" else "${r.value} ${r.unit}",
                            fontWeight = FontWeight.Bold, fontSize = 17.sp
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

private fun readingsByPid(readings: List<ObdReading>, pid: String): String? =
    readings.firstOrNull { it.pid == pid }?.value

@Composable
private fun GaugeCard(title: String, value: String?, unit: String, max: Int) {
    Column(modifier = Modifier) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        Spacer(Modifier.height(8.dp))
        Text("${if (value == null) "—" else value} $unit", fontWeight = FontWeight.Bold, fontSize = 32.sp)
    }
}

@Composable
private fun MetricCard(title: String, value: String?, unit: String) {
    Column(modifier = Modifier) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        Spacer(Modifier.height(8.dp))
        Text("${if (value == null) "—" else value} $unit", fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

// ---------------- Devices: 设备列表 ----------------

@Composable
fun ObdDevicesScreen(
    paired: List<Pair<String, String>>,
    currentAddress: String,
    status: ObdStatus,
    onDeviceSelected: (String, String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OBD 适配器", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("选择已配对的 ELM327 蓝牙适配器",
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    OutlinedButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("刷新")
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (paired.isEmpty()) {
                    Text("没有找到已配对设备，请先在系统蓝牙里配对 OBD 适配器。",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                } else {
                    paired.forEach { (addr, name) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = currentAddress.equals(addr, true),
                                onClick = { onDeviceSelected(addr, name) }
                            )
                            Column {
                                Text(name, fontWeight = FontWeight.Medium)
                                Text(addr, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                        }
                        Divider()
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("状态", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text(when (status) {
                    ObdStatus.CONNECTED -> "OBD 已连接，可开始检测"
                    ObdStatus.CONNECTING -> "正在连接 OBD 适配器…"
                    ObdStatus.ERROR -> "连接失败，请检查适配器是否通电"
                    ObdStatus.DISCONNECTED -> "未连接 OBD 适配器"
                }, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

// ---------------- Settings ----------------

@Composable
fun ObdSettingsScreen(
    prefs: Prefs,
    onAddressChange: (String, String) -> Unit,
    onIntervalChange: (Long) -> Unit,
    onServiceToggle: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit
) {
    var interval by remember { mutableStateOf(prefs.pollingIntervalMs) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("连接设置", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OBD 地址", fontWeight = FontWeight.Medium)
                        Text(prefs.obdAddress.ifBlank { "未设置" },
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    TextButton(onClick = {
                        val addr = prefs.obdAddress
                        val name = prefs.obdName
                        onAddressChange(addr, name)
                    }) { Text("修改") }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("轮询间隔", fontWeight = FontWeight.Medium)
                        Text("${interval / 1000} 秒",
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Slider(
                        value = interval.toFloat() / 1000f,
                        onValueChange = { interval = (it * 1000).toLong() },
                        valueRange = 0.5f..10f,
                        steps = 19
                    )
                }
                OutlinedButton(onClick = { onIntervalChange(interval) }) { Text("保存间隔") }
            }
        }

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("后台服务", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("常驻后台检测")
                        Text("开启后屏幕关闭仍继续读取 OBD 数据",
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(checked = prefs.serviceOn, onCheckedChange = onServiceToggle)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRequestPermissions) { Text("检查/申请权限") }
            }
        }

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("行程", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("最大车速", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Text("${d(prefs.maxSpeedKmh, 1)} km/h", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column {
                        Text("行程里程", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Text("${d(prefs.tripDistanceKm, 2)} km", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("关于", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "OBD 检测 · 基于 ELM327 蓝牙适配器\n" +
                        "读取车速、转速、水温、油位等 OBD-II 数据。\n" +
                        "数据只存在本机，无广告、无账号。",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
