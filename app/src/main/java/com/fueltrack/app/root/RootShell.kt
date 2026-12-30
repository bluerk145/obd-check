package com.fueltrack.app.root

import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * 极简 root 执行器：只在用户主动开启「Root 后台辅助」后调用。
 * 每次执行都是独立的 su 进程，不会常驻，也不会反复请求授权。
 */
object RootShell {
    private const val TAG = "RootShell"

    data class Result(val ok: Boolean, val out: String)

    /** 静默探测 su 是否存在（不弹授权、不执行命令）。 */
    fun hasSuBinary(): Boolean {
        val paths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/system/sbin/su", "/vendor/bin/su", "/debug_ramdisk/su"
        )
        return paths.any { java.io.File(it).exists() } || runQuiet("which su")
    }

    private fun runQuiet(cmd: String): Boolean = try {
        val p = Runtime.getRuntime().exec(arrayOf("/system/bin/sh", "-c", cmd))
        p.waitFor(2, TimeUnit.SECONDS)
        true
    } catch (e: Exception) {
        false
    }

    /** 真正执行一次 su 命令（会触发 Magisk/KernelSU 授权弹窗）。 */
    fun exec(cmd: String, timeoutSec: Long = 8): Result {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val finished = process.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                return Result(false, "timeout")
            }
            val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val err = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = process.exitValue()
            val text = (out + err).trim()
            Log.d(TAG, "su[$cmd] code=$code out=${text.take(200)}")
            Result(code == 0, text)
        } catch (e: Exception) {
            Log.w(TAG, "su failed: ${e.message}")
            Result(false, e.message ?: "exec failed")
        } finally {
            try { process?.destroy() } catch (e: Exception) { }
        }
    }

    fun isRooted(): Boolean = exec("id -u", 5).out.trim() == "0"
}
