package com.fueltrack.app.bt

import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class ObdData(
    val connected: Boolean = false,
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val fuelLevelPct: Double? = null,
    val err: String = ""
)

class Elm327Client(
    private val ctx: Context,
    private val address: String,
    private val onData: (ObdData) -> Unit
) {
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    @Volatile private var running = false

    fun start(parent: CoroutineScope) {
        if (running) return
        running = true
        parent.launch(Dispatchers.IO) { loop() }
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (e: Exception) { }
        socket = null
        input = null
        output = null
        onData(ObdData())
    }

    private suspend fun loop() {
        var backoff = 1000L
        while (running) {
            if (!connect()) {
                onData(ObdData(err = "connect failed"))
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(15000L)
                continue
            }
            backoff = 1000L
            try {
                initElm()
                onData(ObdData(connected = true))
                while (running) {
                    val speed = queryPid("010D")?.let { parseHex2(it) }
                    val rpmRaw = queryPid("010C")?.let { parseHex4(it) }
                    val fuel = queryPid("012F")?.let { parseHex2(it) }
                    onData(
                        ObdData(
                            connected = true,
                            speedKmh = speed,
                            rpm = rpmRaw?.let { it / 4 },
                            fuelLevelPct = fuel?.let { it * 100.0 / 255.0 }
                        )
                    )
                    delay(1000)
                }
            } catch (e: Exception) {
                onData(ObdData(err = e.message ?: "error"))
                try { socket?.close() } catch (e2: Exception) { }
                socket = null
                delay(2000)
            }
        }
    }

    private fun connect(): Boolean {
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return false
        if (address.isBlank()) return false
        val dev = try { adapter.getRemoteDevice(address) } catch (e: Exception) { return false }
        try { adapter.cancelDiscovery() } catch (e: Exception) { }
        val sock = try {
            dev.createRfcommSocketToServiceRecord(
                UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            )
        } catch (e: Exception) {
            return false
        }
        try {
            sock.connect()
        } catch (e: Exception) {
            try { sock.close() } catch (e2: Exception) { }
            return false
        }
        try {
            val m = sock.javaClass.getMethod("setSoTimeout", Int::class.javaPrimitiveType)
            m.invoke(sock, 1500)
        } catch (e: Exception) {
        }
        socket = sock
        input = try { sock.inputStream } catch (e: Exception) { null }
        output = try { sock.outputStream } catch (e: Exception) { null }
        return input != null && output != null
    }

    private fun initElm() {
        writeCmd("ATZ\r")
        readUntilPrompt(1500)
        writeCmd("ATE0\r")
        readUntilPrompt(800)
        writeCmd("ATL0\r")
        readUntilPrompt(800)
        writeCmd("ATSP0\r")
        readUntilPrompt(1200)
    }

    private fun writeCmd(cmd: String) {
        val out = output ?: return
        try {
            out.write(cmd.toByteArray())
            out.flush()
        } catch (e: Exception) {
        }
    }

    private fun readUntilPrompt(timeoutMs: Int): String {
        val inp = input ?: return ""
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        try {
            while (System.currentTimeMillis() < deadline) {
                if (inp.available() > 0) {
                    val b = inp.read()
                    if (b < 0) break
                    sb.append(b.toChar())
                    if (b.toChar() == '>') break
                } else {
                    Thread.sleep(10)
                }
            }
        } catch (e: Exception) {
        }
        return sb.toString()
    }

    private fun queryPid(pid: String): String? {
        writeCmd("$pid\r")
        val resp = readUntilPrompt(1500)
        val line = resp.split("\r", "\n")
            .map { it.replace(" ", "").trim() }
            .firstOrNull { it.startsWith("41") && it.length >= 6 }
        if (line == null) return null
        return line.substring(4)
    }

    private fun parseHex2(hex: String): Int? {
        if (hex.length < 2) return null
        return hex.take(2).toIntOrNull(16)
    }

    private fun parseHex4(hex: String): Int? {
        if (hex.length < 4) return null
        return hex.take(4).toIntOrNull(16)
    }
}
