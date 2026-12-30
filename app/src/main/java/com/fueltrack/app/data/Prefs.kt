package com.fueltrack.app.data

import android.content.Context
import android.content.SharedPreferences

class Prefs(ctx: Context) {
    private val sp: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("obdcheck", Context.MODE_PRIVATE)

    var obdAddress: String
        get() = sp.getString("obdAddress", "") ?: ""
        set(v) = sp.edit().putString("obdAddress", v).apply()

    var obdName: String
        get() = sp.getString("obdName", "") ?: ""
        set(v) = sp.edit().putString("obdName", v).apply()

    var obdPids: String
        get() = sp.getString("obdPids", "010C,010D,0105,012F") ?: ""
        set(v) = sp.edit().putString("obdPids", v).apply()

    var pollingIntervalMs: Long
        get() = sp.getLong("pollingIntervalMs", 1000)
        set(v) = sp.edit().putLong("pollingIntervalMs", v.coerceIn(500, 10000)).apply()

    var serviceOn: Boolean
        get() = sp.getBoolean("serviceOn", false)
        set(v) = sp.edit().putBoolean("serviceOn", v).apply()

    var maxSpeedKmh: Double
        get() = sp.getFloat("maxSpeedKmh", 0.0f).toDouble()
        set(v) = sp.edit().putFloat("maxSpeedKmh", v.toFloat()).apply()

    var tripDistanceKm: Double
        get() = sp.getFloat("tripDistanceKm", 0.0f).toDouble()
        set(v) = sp.edit().putFloat("tripDistanceKm", v.toFloat()).apply()

    fun resetTrip() {
        tripDistanceKm = 0.0
        maxSpeedKmh = 0.0
    }
}
