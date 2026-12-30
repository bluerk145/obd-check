package com.fueltrack.app.data

import android.content.Context
import android.content.SharedPreferences

/** 极简持久化：只保存最近一次 OBD 读数快照与故障码，不再用 SQLite。 */
class Repository(ctx: Context) {
    private val sp: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("obdcheck_repo", Context.MODE_PRIVATE)

    /** 保存最近一次读数（JSON 字符串，由调用方自行序列化） */
    fun saveSnapshot(key: String, json: String) {
        sp.edit().putString("snapshot_$key", json).apply()
    }

    fun loadSnapshot(key: String): String? = sp.getString("snapshot_$key", null)

    fun saveDtcs(codes: List<String>) {
        sp.edit().putString("dtcs", codes.joinToString(",")).apply()
    }

    fun loadDtcs(): List<String> =
        sp.getString("dtcs", "")?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
}
