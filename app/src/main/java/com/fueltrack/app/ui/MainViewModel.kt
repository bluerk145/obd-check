package com.fueltrack.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fueltrack.app.bt.Elm327Client
import com.fueltrack.app.bt.ObdData
import com.fueltrack.app.data.ObdPid
import com.fueltrack.app.data.ObdPids
import com.fueltrack.app.data.ObdReading
import com.fueltrack.app.data.ObdStatus
import com.fueltrack.app.data.Prefs
import com.fueltrack.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val ctx: Application = app
    val prefs = Prefs(app)
    val repo = Repository(app)

    /** 当前 OBD 连接状态 */
    private val _status = MutableStateFlow(ObdStatus.DISCONNECTED)
    val status: StateFlow<ObdStatus> = _status

    /** 当前读数列表 */
    private val _readings = MutableStateFlow(emptyList<ObdReading>())
    val readings: StateFlow<List<ObdReading>> = _readings

    /** 最后错误信息 */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** 行程最大速度 */
    private val _maxSpeed = MutableStateFlow(0.0)
    val maxSpeed: StateFlow<Double> = _maxSpeed

    /** 行程里程（简易估算：按当前车速 × 时间累加） */
    private val _tripDistance = MutableStateFlow(0.0)
    val tripDistance: StateFlow<Double> = _tripDistance

    private var client: Elm327Client? = null
    private var pollJob: Job? = null
    private var lastTs: Long = 0L

    init {
        _readings.value = ObdPids.all.map { pid ->
            ObdReading(pid.code, pid.name, null, pid.unit)
        }
    }

    /** 启动 OBD 检测 */
    fun startObd(scope: CoroutineScope) {
        val addr = prefs.obdAddress
        if (addr.isBlank()) {
            _error.value = "未选择 OBD 设备"
            return
        }
        _status.value = ObdStatus.CONNECTING
        _error.value = null

        client = Elm327Client(ctx.applicationContext, addr) { data ->
            if (data.err.isNotBlank()) {
                _status.value = ObdStatus.ERROR
                _error.value = data.err
                return@Elm327Client
            }
            if (!data.connected) {
                _status.value = ObdStatus.DISCONNECTED
                return@Elm327Client
            }
            _status.value = ObdStatus.CONNECTED
            val now = System.currentTimeMillis()
            val dt = if (lastTs == 0L) 0.0 else (now - lastTs) / 1000.0
            lastTs = now

            val spd = (data.speedKmh ?: 0).toDouble()
            val cur = _tripDistance.value
            _tripDistance.value = cur + spd * dt / 3600.0
            if (spd > _maxSpeed.value) _maxSpeed.value = spd

            val list = _readings.value.map { r ->
                when (r.pid) {
                    "010C" -> r.copy(value = data.rpm?.toString(), updatedAt = now)
                    "010D" -> r.copy(value = data.speedKmh?.toString(), updatedAt = now)
                    "0105" -> r.copy(value = null, updatedAt = now) // 未解析，保留位置
                    "012F" -> r.copy(value = data.fuelLevelPct?.let { "%.0f".format(it) }, updatedAt = now)
                    else -> r
                }
            }
            _readings.value = list
            repo.saveSnapshot("latest", list.joinToString(";") { it.pid + "=" + (it.value ?: "-") })
        }
        client?.start(scope)

        // 轮询刷新 UI（Elm327Client 内部已 1s 回调，这里保持状态）
        pollJob = scope.launch(Dispatchers.Default) {
            while (pollJob?.isActive == true) {
                delay(5000)
                if (client == null || _status.value == ObdStatus.DISCONNECTED) break
            }
        }
    }

    /** 停止 OBD 检测 */
    fun stopObd() {
        client?.stop()
        client = null
        pollJob?.cancel()
        pollJob = null
        _status.value = ObdStatus.DISCONNECTED
        lastTs = 0L
    }

    fun resetTrip() {
        prefs.resetTrip()
        _maxSpeed.value = 0.0
        _tripDistance.value = 0.0
    }

    override fun onCleared() {
        super.onCleared()
        stopObd()
    }
}
