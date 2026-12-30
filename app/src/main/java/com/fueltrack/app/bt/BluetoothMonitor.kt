package com.fueltrack.app.bt

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothA2dp
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build

object BluetoothMonitor {

    fun adapter(ctx: Context): BluetoothAdapter? =
        (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun isEnabled(ctx: Context): Boolean = adapter(ctx)?.isEnabled == true

    /** 已配对设备：address to name */
    fun pairedDevices(ctx: Context): List<Pair<String, String>> {
        val a = adapter(ctx) ?: return emptyList()
        val out = mutableListOf<Pair<String, String>>()
        try {
            a.bondedDevices?.forEach { d ->
                val name = try { d.name } catch (e: SecurityException) { null } ?: d.address
                out += d.address to name
            }
        } catch (e: SecurityException) {
        }
        return out.sortedBy { it.second }
    }

    fun deviceName(ctx: Context, address: String): String {
        return pairedDevices(ctx).firstOrNull { it.first.equals(address, true) }?.second ?: address
    }

    /**
     * 免提/耳机类蓝牙是否与目标设备保持连接。
     * 用公开的 Headset/A2dp profile 代理查询，避免隐藏 API。
     */
    fun isAudioConnected(ctx: Context, address: String): Boolean {
        val a = adapter(ctx) ?: return false
        if (!a.isEnabled) return false
        val dev = try { a.getRemoteDevice(address) } catch (e: IllegalArgumentException) { null } ?: return false
        val key = dev.address.uppercase()

        // 1) 广播缓存
        if (aclCache.containsKey(key)) return aclCache[key] == true

        // 2) profile 代理
        try {
            if (a.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED) {
                val proxy = headsetProxy ?: return catchConnect(a, dev)
                if (proxy.connectedDevices?.any { it.address.equals(key, true) } == true) return true
            }
            if (a.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED) {
                val proxy = a2dpProxy ?: return catchConnect(a, dev)
                if (proxy.connectedDevices?.any { it.address.equals(key, true) } == true) return true
            }
        } catch (e: SecurityException) {
        } catch (e: Exception) {
        }
        return catchConnect(a, dev)
    }

    private var headsetProxy: BluetoothHeadset? = null
    private var a2dpProxy: BluetoothA2dp? = null

    private fun catchConnect(a: BluetoothAdapter, dev: BluetoothDevice): Boolean {
        return try {
            // 反射兜底：BluetoothDevice.isConnected()（部分 ROM 可用）
            val m = BluetoothDevice::class.java.getMethod("isConnected")
            m.isAccessible = true
            m.invoke(dev) as? Boolean ?: false
        } catch (e: Exception) {
            false
        }
    }

    fun registerProfileProxies(ctx: Context) {
        val a = adapter(ctx) ?: return
        try {
            a.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    when (profile) {
                        BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
                        BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    when (profile) {
                        BluetoothProfile.HEADSET -> headsetProxy = null
                        BluetoothProfile.A2DP -> a2dpProxy = null
                    }
                }
            }, BluetoothProfile.HEADSET)
            a.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    when (profile) {
                        BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
                        BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    when (profile) {
                        BluetoothProfile.HEADSET -> headsetProxy = null
                        BluetoothProfile.A2DP -> a2dpProxy = null
                    }
                }
            }, BluetoothProfile.A2DP)
        } catch (e: Exception) {
        }
    }

    private val aclCache = HashMap<String, Boolean>()

    fun startAclWatch(ctx: Context) {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val act = intent?.action ?: return
                val dev = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                else
                    @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                val addr = dev?.address?.uppercase() ?: return
                when (act) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> aclCache[addr] = true
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> aclCache[addr] = false
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.registerReceiver(r, filter, Context.RECEIVER_EXPORTED)
            } else {
                ctx.registerReceiver(r, filter)
            }
            receiver = r
        } catch (e: Exception) {
        }
    }

    private var receiver: BroadcastReceiver? = null

    fun stopAclWatch(ctx: Context) {
        receiver?.let {
            try { ctx.unregisterReceiver(it) } catch (e: Exception) { }
        }
        receiver = null
        aclCache.clear()
    }
}
