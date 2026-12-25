package com.nayze.studio.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ProjectFile(val path: String, val content: String)

class Project(val id: String, val name: String, val template: String) {
    val files = mutableStateListOf<ProjectFile>()
}

/** Paket yang ada di folder project, dibaca langsung dari disk. */
data class InstalledPackage(val name: String, val version: String, val installed: Boolean)

enum class LogType { INFO, ERROR }

data class LogLine(val time: String, val type: LogType, val message: String)

data class EnvVar(val key: String, val value: String)

object Redaction {
    // Pola secret: *_KEY, *_SECRET, *_TOKEN, *_PASSWORD
    private val secretPattern = Regex("""\b([A-Za-z0-9_]*_(?:KEY|SECRET|TOKEN|PASSWORD))=\S+""")

    fun redact(text: String): String =
        secretPattern.replace(text) { "${it.groupValues[1]}=******" }
}

/**
 * Penyimpanan project. File project ada di folder aplikasi (projects/<nama>/),
 * daftar project di projects.json, dan env var di env.json.
 */
object Store {
    val projects = mutableStateListOf<Project>()
    val logs = mutableStateListOf<LogLine>()
    val envVars = mutableStateListOf<EnvVar>()
    val revealedKeys = mutableStateListOf<String>()

    var activeProjectId by mutableStateOf<String?>(null)
    var activeFile by mutableStateOf("index.html")
    var previewUrl by mutableStateOf<String?>(null)

    private var baseDir: File? = null

    private fun base(): File = baseDir ?: error("Store belum dimuat")
    private fun projectDir(p: Project): File = File(base(), "projects/${p.name}")
    private fun indexFile(): File = File(base(), "projects.json")
    private fun envFile(): File = File(base(), "env.json")
    private var envReadable = true

    /** Dipanggil sekali saat aplikasi dibuka. */
    fun load(context: Context) {
        baseDir = context.filesDir
        projects.clear()
        val index = indexFile()
        if (index.exists()) {
            try {
                val arr = JSONArray(index.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val project = Project(o.getString("id"), o.getString("name"), o.getString("template"))
                    val paths = o.getJSONArray("files")
                    for (j in 0 until paths.length()) {
                        val path = paths.getString(j)
                        val f = File(projectDir(project), path)
                        if (f.exists()) project.files.add(ProjectFile(path, f.readText()))
                    }
                    if (project.files.isNotEmpty()) projects.add(project)
                }
            } catch (e: Exception) {
                projects.clear()
                log(LogType.ERROR, "projects.json tidak terbaca, daftar dimulai dari awal: ${e.message}")
            }
        }
        if (projects.isEmpty()) {
            createProject("Vite Vanilla")
        } else {
            selectProject(projects.first())
            log(LogType.INFO, "${projects.size} project dimuat dari penyimpanan")
        }
        loadEnv()
        log(LogType.INFO, "Nayze Studio siap")
    }

    private fun loadEnv() {
        val envF = envFile()
        if (!envF.exists()) {
            // Mulai dari daftar kosong. Tidak ada nilai contoh yang ikut tersimpan.
            envVars.clear()
            writeEnv()
            return
        }
        try {
            val text = envF.readText()
            val encrypted = text.trimStart().startsWith("{")
            val arr = if (encrypted) {
                JSONArray(EnvCrypto.decrypt(JSONObject(text).getString("data")))
            } else {
                // Format lama (plaintext). Dibaca, lalu disimpan ulang terenkripsi.
                JSONArray(text)
            }
            envVars.clear()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                envVars.add(EnvVar(o.getString("key"), o.getString("value")))
            }
            envReadable = true
            if (!encrypted) writeEnv()
        } catch (e: Exception) {
            // File tidak bisa dibuka (misalnya kunci Keystore hilang). Jangan ditimpa.
            envVars.clear()
            envReadable = false
            log(LogType.ERROR, "env.json tidak bisa dibuka: ${e.message}")
        }
    }

    fun activeProject(): Project? = projects.firstOrNull { it.id == activeProjectId }

    fun selectProject(project: Project) {
        activeProjectId = project.id
        activeFile = project.files.first().path
    }

    fun createProject(template: String): Project {
        val id = System.currentTimeMillis().toString()
        val name = template.lowercase().replace(" ", "-") + "-" + (projects.size + 1)
        val project = Project(id, name, template)
        project.files.addAll(templateFiles(template))
        projects.add(0, project)
        selectProject(project)
        persist(project)
        log(LogType.INFO, "Project $name dibuat dari template $template")
        return project
    }

    private fun templateFiles(template: String): List<ProjectFile> = when {
        template.startsWith("Express") -> listOf(
            ProjectFile(
                "server.js",
                "const express = require('express')\nconst app = express()\n" +
                    "app.get('/', (req, res) => res.send('Halo dari Nayze Studio'))\n" +
                    "app.listen(3000)\n",
            ),
            ProjectFile("package.json", "{\n  \"name\": \"express-app\",\n  \"main\": \"server.js\"\n}\n"),
        )
        template.startsWith("Vite") -> listOf(
            ProjectFile(
                "index.html",
                "<!doctype html>\n<html>\n<body>\n  <div id=\"app\"></div>\n" +
                    "  <script type=\"module\" src=\"/main.js\"></script>\n</body>\n</html>\n",
            ),
            ProjectFile("main.js", "document.getElementById('app').innerHTML = '<h1>Halo!</h1>'\n"),
        )
        else -> listOf(
            ProjectFile("index.html", "<!doctype html>\n<html>\n<body>\n  <h1>Halo!</h1>\n</body>\n</html>\n"),
        )
    }

    /** Dipanggil setiap perubahan di editor: langsung ditulis ke disk. */
    fun saveFile(project: Project, path: String, content: String) {
        val index = project.files.indexOfFirst { it.path == path }
        if (index >= 0) project.files[index] = ProjectFile(path, content)
        writeFile(projectDir(project), path, content)
    }

    /** Tombol Simpan: tulis semua file project dan daftar project. */
    fun saveAll(project: Project) {
        persist(project)
        log(LogType.INFO, "Project ${project.name} tersimpan di penyimpanan HP")
    }

    /** Paket di folder project. Diambil dari package.json, atau dari isi node_modules jika package.json kosong. */
    fun installedPackages(project: Project): List<InstalledPackage> {
        val dir = projectDir(project)
        val modules = File(dir, "node_modules")
        val declared = readDeclared(File(dir, "package.json"))
        val names = if (declared.isNotEmpty()) declared else topLevelModules(modules)
        return names.map { name ->
            val manifest = File(modules, "$name/package.json")
            if (manifest.exists()) {
                InstalledPackage(name, readVersion(manifest), true)
            } else {
                InstalledPackage(name, "belum terpasang", false)
            }
        }
    }

    private fun readDeclared(pj: File): List<String> {
        if (!pj.exists()) return emptyList()
        return try {
            val o = JSONObject(pj.readText())
            val out = mutableListOf<String>()
            for (key in listOf("dependencies", "devDependencies")) {
                val deps = o.optJSONObject(key) ?: continue
                deps.keys().forEach { out.add(it) }
            }
            out.distinct()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun topLevelModules(modules: File): List<String> {
        if (!modules.isDirectory) return emptyList()
        val out = mutableListOf<String>()
        modules.listFiles()?.forEach { f ->
            if (f.name.startsWith(".")) return@forEach
            if (f.name.startsWith("@") && f.isDirectory) {
                f.listFiles()?.forEach { sub -> out.add(f.name + "/" + sub.name) }
            } else if (f.isDirectory) {
                out.add(f.name)
            }
        }
        return out.sorted()
    }

    private fun readVersion(manifest: File): String =
        try {
            JSONObject(manifest.readText()).optString("version", "?")
        } catch (e: Exception) {
            "?"
        }

    private fun persist(project: Project) {
        val dir = projectDir(project)
        dir.mkdirs()
        project.files.forEach { writeFile(dir, it.path, it.content) }
        writeIndex()
    }

    private fun writeFile(dir: File, path: String, content: String) {
        val out = File(dir, path)
        out.parentFile?.mkdirs()
        out.writeText(content)
    }

    private fun writeIndex() {
        val arr = JSONArray()
        projects.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("template", p.template)
                    put("files", JSONArray(p.files.map { it.path }))
                },
            )
        }
        indexFile().writeText(arr.toString())
    }

    private fun writeEnv() {
        if (!envReadable) {
            log(LogType.ERROR, "Env tidak disimpan karena env.json tidak bisa dibuka")
            return
        }
        val arr = JSONArray()
        envVars.forEach { arr.put(JSONObject().put("key", it.key).put("value", it.value)) }
        val payload = EnvCrypto.encrypt(arr.toString())
        envFile().writeText(JSONObject().put("v", 1).put("data", payload).toString())
    }

    fun log(type: LogType, message: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        logs.add(0, LogLine(time, type, Redaction.redact(message)))
        if (logs.size > 500) logs.removeAt(logs.lastIndex)
    }

    fun addEnv(key: String, value: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        envVars.add(EnvVar(clean, value))
        writeEnv()
        log(LogType.INFO, "Env $clean ditambahkan")
    }

    fun removeEnv(key: String) {
        envVars.removeAll { it.key == key }
        revealedKeys.remove(key)
        writeEnv()
        log(LogType.INFO, "Env $key dihapus")
    }

    /** Mengubah nama dan nilai. Nilai selalu kembali tersembunyi setelah diubah. */
    fun updateEnv(oldKey: String, newKey: String, newValue: String) {
        val clean = newKey.trim()
        if (clean.isEmpty()) return
        val idx = envVars.indexOfFirst { it.key == oldKey }
        if (idx < 0) return
        envVars[idx] = EnvVar(clean, newValue)
        revealedKeys.remove(oldKey)
        revealedKeys.remove(clean)
        writeEnv()
        log(LogType.INFO, "Env $clean diubah")
    }

    fun reveal(key: String) {
        if (key !in revealedKeys) revealedKeys.add(key)
        log(LogType.INFO, "$key ditampilkan di layar (nilai tidak dicatat)")
    }

    fun hide(key: String) {
        revealedKeys.remove(key)
    }
}
