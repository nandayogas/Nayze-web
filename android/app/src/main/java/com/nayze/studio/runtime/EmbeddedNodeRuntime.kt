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
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean

class EmbeddedNodeRuntime(private val context: Context) : NodeRuntime {
    private var state by mutableStateOf<RuntimeStatus>(RuntimeStatus.NotIntegrated)
    private var version by mutableStateOf<String?>(null)

    override val status: RuntimeStatus get() = state
    override val nodeVersion: String? get() = version

    private val started = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun updateState(value: RuntimeStatus) {
        mainHandler.post { state = value }
    }

    private fun updateVersion(value: String?) {
        mainHandler.post { version = value }
    }

    private fun logOnMain(line: String) {
        mainHandler.post { Store.log(LogType.INFO, line) }
    }

    override suspend fun ensureStarted(): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (started.compareAndSet(false, true)) {
                updateState(RuntimeStatus.Starting)
                copyNpmFromAssets()
                val script = copyBootstrap()
                Os.setenv("HOME", context.filesDir.absolutePath, true)
                Os.setenv("TMPDIR", context.cacheDir.absolutePath, true)
                Os.setenv("NAYZE_FILES", context.filesDir.absolutePath, true)
                NodeNative.logListener = { line -> logOnMain(line) }
                Thread({
                    val code = NodeNative.startNode(arrayOf("node", script.absolutePath))
                    updateState(RuntimeStatus.Failed("Node berhenti dengan kode $code"))
                }, "nodejs-main").start()
            }
            val node = waitForHealth()
            updateVersion(node)
            updateState(RuntimeStatus.Ready)
            Result.success(node)
        } catch (e: Throwable) {
            updateState(RuntimeStatus.Failed(e.message ?: e.javaClass.simpleName))
            Result.failure(e)
        }
    }

    override suspend fun installPackage(name: String, onLog: (String) -> Unit): Result<Unit> {
        val project = Store.activeProject()
            ?: return Result.failure(IllegalStateException("Pilih project dulu sebelum install paket."))
        val start = ensureStarted()
        if (start.isFailure) {
            return Result.failure(start.exceptionOrNull() ?: IllegalStateException("Runtime gagal"))
        }
        val dir = File(context.filesDir, "projects/${project.name}")
        mainHandler.post { onLog("Memasang $name di ${project.name}...") }
        return withContext(Dispatchers.IO) {
            runCatching {
                val encodedPkg = URLEncoder.encode(name, "UTF-8")
                val encodedDir = URLEncoder.encode(dir.absolutePath, "UTF-8")
                val (code, body) = httpRaw(
                    "http://127.0.0.1:$PORT/install?pkg=$encodedPkg&dir=$encodedDir",
                    180_000,
                )
                val json = JSONObject(body)
                if (code != 200 || !json.optBoolean("ok", false)) {
                    error(apiError(json, code))
                }
                mainHandler.post {
                    onLog("$name terpasang di ${project.name} (${json.optLong("ms")} ms)")
                }
                Unit
            }
        }
    }

    override suspend fun startDevServer(projectId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val project = Store.projects.firstOrNull { it.id == projectId }
                ?: error("Project tidak ditemukan")
            val dir = File(context.filesDir, "projects/${project.name}")
            dir.mkdirs()
            project.files.forEach { f ->
                val out = File(dir, f.path)
                out.parentFile?.mkdirs()
                out.writeText(f.content)
            }

            ensureStarted().getOrThrow()

            val encodedDir = URLEncoder.encode(dir.absolutePath, "UTF-8")
            logOnMain("Menyiapkan preview ${project.name}...")
            val (code, body) = httpRaw("http://127.0.0.1:$PORT/preview/start?dir=$encodedDir", 30_000)
            val json = JSONObject(body)
            if (code != 200 || !json.optBoolean("ok", false)) {
                error(apiError(json, code))
            }
            val url = json.getString("url")
            logOnMain("Preview berjalan di $url")
            url
        }
    }

    private fun copyBootstrap(): File {
        val dir = File(context.filesDir, "runtime").apply { mkdirs() }
        val out = File(dir, "bootstrap.js")
        context.assets.open("runtime/bootstrap.js").use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        return out
    }

    /** npm dikemas ke assets oleh CI. Salin sekali ke penyimpanan aplikasi. */
    private fun copyNpmFromAssets() {
        val hasNpm = (context.assets.list("runtime") ?: emptyArray()).contains("npm")
        if (!hasNpm) return
        val marker = File(context.filesDir, "runtime/npm.$NPM_VERSION.ok")
        if (marker.exists()) return
        val target = File(context.filesDir, "runtime/npm")
        target.deleteRecursively()
        copyAssetTree("runtime/npm", target)
        marker.parentFile?.mkdirs()
        marker.writeText(NPM_VERSION)
    }

    private fun copyAssetTree(assetPath: String, dest: File) {
        val children = context.assets.list(assetPath) ?: return
        if (children.isEmpty()) {
            dest.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { input.copyTo(it) }
            }
            return
        }
        dest.mkdirs()
        children.forEach { child -> copyAssetTree("$assetPath/$child", File(dest, child)) }
    }

    private suspend fun waitForHealth(): String {
        repeat(40) {
            val result = runCatching { httpRaw("http://127.0.0.1:$PORT/health", 2000) }.getOrNull()
            if (result != null && result.first == 200) {
                return JSONObject(result.second).optString("node", "tidak diketahui")
            }
            delay(500)
        }
        throw IllegalStateException("Node tidak merespons di 127.0.0.1:$PORT setelah 20 detik")
    }

    override suspend fun buildProject(projectId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val project = Store.projects.firstOrNull { it.id == projectId }
                ?: error("Project tidak ditemukan")
            val dir = File(context.filesDir, "projects/${project.name}")
            dir.mkdirs()
            project.files.forEach { f ->
                val out = File(dir, f.path)
                out.parentFile?.mkdirs()
                out.writeText(f.content)
            }

            ensureStarted().getOrThrow()

            val encodedDir = URLEncoder.encode(dir.absolutePath, "UTF-8")
            logOnMain("Build ${project.name} dimulai...")
            val (code, body) = httpRaw("http://127.0.0.1:$PORT/vite/build?dir=$encodedDir", 180_000)
            val json = JSONObject(body)
            if (code != 200 || !json.optBoolean("ok", false)) {
                error(apiError(json, code))
            }
            val count = json.optJSONArray("files")?.length() ?: 0
            logOnMain("Build ${project.name} selesai: $count file di dist/")
            "Build selesai: $count file di dist/"
        }
    }

    private fun apiError(json: JSONObject, code: Int): String {
        val msg = json.optString("error", "HTTP $code")
        val extra = listOfNotNull(
            json.optString("code", "").takeIf { it.isNotEmpty() }?.let { "kode: $it" },
            json.optString("cmd", "").takeIf { it.isNotEmpty() }?.let { "perintah: $it" },
            json.optString("path", "").takeIf { it.isNotEmpty() }?.let { "path: $it" },
        )
        val stack = json.optString("stack", "")
        return (listOf(msg) + extra + listOfNotNull(stack.takeIf { it.isNotBlank() })).joinToString("\n")
    }

    private fun httpRaw(url: String, readTimeoutMs: Int): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 2000
        conn.readTimeout = readTimeoutMs
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to body
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val PORT = 4317
        private const val NPM_VERSION = "10.8.3"
    }
}
