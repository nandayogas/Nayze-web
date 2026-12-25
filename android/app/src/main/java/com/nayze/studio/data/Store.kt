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
 * dan daftar project di projects.json. Setiap perubahan langsung ditulis ke disk.
 */
object Store {
    val projects = mutableStateListOf<Project>()
    val logs = mutableStateListOf<LogLine>()
    val packages = mutableStateListOf("react", "react-dom", "vite")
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
    private fun packagesFile(): File = File(base(), "packages.json")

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
        loadEnvAndPackages()
        log(LogType.INFO, "Nayze Studio siap")
    }

    private fun loadEnvAndPackages() {
        val envF = envFile()
        if (envF.exists()) {
            try {
                envVars.clear()
                val arr = JSONArray(envF.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    envVars.add(EnvVar(o.getString("key"), o.getString("value")))
                }
            } catch (e: Exception) {
                log(LogType.ERROR, "env.json tidak terbaca: ${e.message}")
            }
        } else {
            // Nilai contoh hanya untuk pertama kali. Setelah itu mengikuti penyimpanan.
            envVars.clear()
            envVars.add(EnvVar("API_KEY", "sk-demo-123"))
            envVars.add(EnvVar("BASE_URL", "https://api.example.com"))
            writeEnv()
        }
        val pkgF = packagesFile()
        if (pkgF.exists()) {
            try {
                packages.clear()
                val arr = JSONArray(pkgF.readText())
                for (i in 0 until arr.length()) packages.add(arr.getString(i))
            } catch (e: Exception) {
                log(LogType.ERROR, "packages.json tidak terbaca: ${e.message}")
            }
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

    fun addPackage(name: String) {
        if (name !in packages) packages.add(name)
        writePackages()
    }

    private fun writeEnv() {
        val arr = JSONArray()
        envVars.forEach { arr.put(JSONObject().put("key", it.key).put("value", it.value)) }
        envFile().writeText(arr.toString())
    }

    private fun writePackages() {
        packagesFile().writeText(JSONArray(packages.toList()).toString())
    }

    fun reveal(key: String) {
        if (key !in revealedKeys) revealedKeys.add(key)
        log(LogType.INFO, "$key ditampilkan di layar (nilai tidak dicatat)")
    }

    fun hide(key: String) {
        revealedKeys.remove(key)
    }
}
