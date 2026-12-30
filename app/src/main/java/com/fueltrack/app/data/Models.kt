package com.fueltrack.app.data

/** OBD-II 标准 PID，用于前端显示与轮询 */
data class ObdPid(
    val code: String,        // 如 "010C"
    val name: String,        // 如 "发动机转速"
    val unit: String,        // 如 "rpm"
    val enabled: Boolean = true
)

/** 单次 OBD 读数 */
data class ObdReading(
    val pid: String,
    val name: String,
    val value: String?,      // 格式化后的显示值，null 表示未读到
    val unit: String,
    val updatedAt: Long = System.currentTimeMillis()
)

/** OBD 设备配对信息 */
data class ObdDevice(
    val address: String,
    val name: String,
    val connected: Boolean = false
)

/** 故障码 DTC */
data class DtcCode(
    val code: String,
    val description: String
)

/** 检测状态 */
enum class ObdStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

object ObdPids {
    /** 常用 OBD-II 模式 01 PID 列表 */
    val all = listOf(
        ObdPid("010C", "发动机转速", "rpm"),
        ObdPid("010D", "车速", "km/h"),
        ObdPid("0105", "冷却液温度", "℃"),
        ObdPid("012F", "油位", "%"),
        ObdPid("0111", "节气门位置", "%"),
        ObdPid("0104", "计算负载", "%"),
        ObdPid("010B", "进气歧管压力", "kPa"),
        ObdPid("010F", "进气温度", "℃")
    )

    fun byCode(code: String) = all.firstOrNull { it.code == code }
}
