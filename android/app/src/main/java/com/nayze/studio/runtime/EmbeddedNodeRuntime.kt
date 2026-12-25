package com.nayze.studio.runtime

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.system.Os
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nayze.studio.data.LogType
import com.nayze.studio.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class EmbeddedNodeRuntime(private val context: Context) : NodeRuntime {
    private var state by mutableStateOf<RuntimeStatus>(RuntimeStatus.NotIntegrated)
    override val status: RuntimeStatus get() = state

    private val started = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun updateState(value: RuntimeStatus) {
        mainHandler.post { state = value }
    }

    private fun logOnMain(line: String) {
        mainHandler.post { Store.log(LogType.INFO, line) }
    }

    override suspend fun ensureStarted(): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (started.compareAndSet(false, true)) {
                updateState(RuntimeStatus.Starting)
                val script = copyBootstrap()
                android.system.Os.setenv("HOME", context.filesDir.absolutePath, true)
                android.system.Os.setenv("TMPDIR", context.cacheDir.absolutePath, true)
                NodeNative.logListener = { line -> logOnMain(line) }
                Thread({
                    val code = NodeNative.startNode(arrayOf("node", script.absolutePath))
                    updateState(RuntimeStatus.Failed("Node berhenti dengan kode $code"))
                }, "nodejs-main").start()
            }
            val version = waitForHealth()
            updateState(RuntimeStatus.Ready)
            Result.success(version)
        } catch (e: Throwable) {
            updateState(RuntimeStatus.Failed(e.message ?: e.javaClass.simpleName))
            Result.failure(e)
        }
    }

    override suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit> =
        Result.failure(IllegalStateException("npm install belum dibuat. Ini tahap berikutnya."))

    override suspend fun startDevServer(projectId: String): Result<String> =
        Result.failure(IllegalStateException("Dev server belum dibuat. Ini tahap berikutnya."))

    private fun copyBootstrap(): File {
        val dir = File(context.filesDir, "runtime").apply { mkdirs() }
        val out = File(dir, "bootstrap.js")
        context.assets.open("runtime/bootstrap.js").use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        return out
    }

    private suspend fun waitForHealth(): String {
        repeat(40) {
            val body = runCatching { httpGet("http://127.0.0.1:$PORT/health") }.getOrNull()
            if (body != null) {
                return JSONObject(body).optString("node", "tidak diketahui")
            }
            delay(500)
        }
        throw IllegalStateException("Node tidak merespons di 127.0.0.1:$PORT setelah 20 detik")
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 1000
        conn.readTimeout = 2000
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val PORT = 4317
    }
}
