package com.nayze.studio.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/** Penyimpanan sementara di memori. Belum disimpan ke Room atau file. */
object Store {
    val projects = mutableStateListOf<Project>()
    val logs = mutableStateListOf<LogLine>()
    val packages = mutableStateListOf("react", "react-dom", "vite")
    val envVars = mutableStateListOf<EnvVar>()
    val revealedKeys = mutableStateListOf<String>()

    var activeProjectId by mutableStateOf<String?>(null)
    var activeFile by mutableStateOf("index.html")
    var previewUrl by mutableStateOf<String?>(null)

    init {
        createProject("Vite Vanilla")
        envVars.add(EnvVar("API_KEY", "sk-demo-123"))
        envVars.add(EnvVar("BASE_URL", "https://api.example.com"))
        log(LogType.INFO, "Nayze Studio siap")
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

    fun saveFile(project: Project, path: String, content: String) {
        val index = project.files.indexOfFirst { it.path == path }
        if (index >= 0) project.files[index] = ProjectFile(path, content)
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
        log(LogType.INFO, "Env $clean ditambahkan")
    }

    fun reveal(key: String) {
        if (key !in revealedKeys) revealedKeys.add(key)
        log(LogType.INFO, "$key ditampilkan di layar (nilai tidak dicatat)")
    }

    fun hide(key: String) {
        revealedKeys.remove(key)
    }
}
