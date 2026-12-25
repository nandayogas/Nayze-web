package com.nayze.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.nayze.studio.data.InstalledPackage
import com.nayze.studio.e2e.E2eRunner
import com.nayze.studio.data.LogType
import com.nayze.studio.data.Store
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.components.StudioCard
import com.nayze.studio.ui.components.runtimeReason
import com.nayze.studio.ui.theme.NzError
import com.nayze.studio.ui.theme.NzSuccess
import com.nayze.studio.ui.theme.NzTextSecondary

private enum class ToolSection(val label: String) {
    PACKAGES("Package"),
    CONSOLE("Console"),
    TESTS("E2E"),
    ENV("Env & Build"),
}

private val REGISTRY = listOf("vite", "react", "react-dom", "vue", "express", "astro", "typescript", "axios", "zod")

@Composable
fun ToolsScreen(runtime: NodeRuntime) {
    var section by remember { mutableStateOf(ToolSection.PACKAGES) }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        ScrollableTabRow(selectedTabIndex = section.ordinal, edgePadding = 0.dp) {
            ToolSection.entries.forEach { s ->
                Tab(
                    selected = s == section,
                    onClick = { section = s },
                    text = { Text(s.label) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (section) {
                ToolSection.PACKAGES -> PackageSection(runtime)
                ToolSection.CONSOLE -> ConsoleSection()
                ToolSection.TESTS -> TestSection(runtime)
                ToolSection.ENV -> EnvBuildSection(runtime)
            }
        }
    }
}

@Composable
private fun PackageSection(runtime: NodeRuntime) {
    var query by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var installed by remember { mutableStateOf(emptyList<InstalledPackage>()) }
    val scope = rememberCoroutineScope()
    val project = Store.activeProject()

    fun refresh() {
        installed = project?.let { Store.installedPackages(it) } ?: emptyList()
    }

    LaunchedEffect(project?.id) { refresh() }

    if (project == null) {
        EmptyState("Belum ada project", "Buat atau buka project dulu. Paket dipasang ke project aktif.")
        return
    }

    val typed = query.trim()
    val candidates = buildList {
        REGISTRY.filter { it.contains(typed, ignoreCase = true) }.forEach { add(it) }
        if (typed.isNotEmpty() && typed !in REGISTRY) add(typed)
    }
    val installedNames = installed.filter { it.installed }.map { it.name }.toSet()

    Text("Project aktif: ${project.name}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Nama paket, misalnya axios") },
        singleLine = true,
    )

    candidates.forEach { name ->
        val isInstalled = name in installedNames
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        when {
                            isInstalled -> "Terpasang"
                            busy == name -> "Memasang..."
                            else -> "Belum terpasang"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NzTextSecondary,
                    )
                }
                Button(
                    enabled = !isInstalled && busy == null,
                    onClick = {
                        busy = name
                        message = null
                        scope.launch {
                            runtime.installPackage(name) { line -> Store.log(LogType.INFO, line) }
                                .onSuccess { refresh() }
                                .onFailure { e ->
                                    message = e.message
                                    Store.log(LogType.ERROR, "Install $name gagal: ${e.message}")
                                }
                            busy = null
                        }
                    },
                ) {
                    Text("Install")
                }
            }
        }
    }

    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = NzError) }

    Text("Terpasang di project ini", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
    if (installed.none { it.installed }) {
        Text("Belum ada paket. Install dari daftar di atas.", style = MaterialTheme.typography.bodySmall, color = NzTextSecondary)
    }
    installed.filter { it.installed }.forEach { pkg ->
        Text(
            "${pkg.name}  ${pkg.version}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun ConsoleSection() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            Store.log(LogType.INFO, "Env: API_KEY=sk-demo-123 BASE_URL=https://api.example.com DB_PASSWORD=hunter2")
        }) {
            Text("Tes redaksi")
        }
        OutlinedButton(onClick = { Store.logs.clear() }) {
            Text("Bersihkan")
        }
    }

    if (Store.logs.isEmpty()) {
        EmptyState("Belum ada log", "Log server dan install akan muncul di sini.")
    }

    Store.logs.forEach { line ->
        StudioCard {
            Text(
                "[${line.time}] ${line.message}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (line.type == LogType.ERROR) NzError else NzSuccess,
            )
        }
    }
}

@Composable
private fun TestSection(runtime: NodeRuntime) {
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    var running by remember { mutableStateOf(false) }

    StudioCard {
        Text("Skenario contoh", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        listOf("Buka URL", "Klik tombol", "Assert visible").forEachIndexed { index, step ->
            Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
        }
    }
    Text("Belum dijalankan.", style = MaterialTheme.typography.bodySmall, color = NzTextSecondary)
    Button(
        enabled = !running,
        onClick = {
            running = true
            scope.launch {
                try {
                    val url = Store.previewUrl
                    results = if (url == null) {
                        listOf("Jalankan project dulu dari tab Editor.")
                    } else {
                        E2eRunner.run(url)
                    }
                } finally {
                    running = false
                }
            }
        },
    ) {
        Text(if (running) "Berjalan..." else "Jalankan test")
    }
    results.forEach { line ->
        Text(
            line,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = NzTextSecondary,
        )
    }
    Text(
        runtimeReason(runtime.status) + " Test dijalankan di WebView tab Preview.",
        style = MaterialTheme.typography.bodySmall,
        color = NzTextSecondary,
    )
}

@Composable
private fun EnvBuildSection(runtime: NodeRuntime) {
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var askKey by remember { mutableStateOf<String?>(null) }
    var editKey by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editValue by remember { mutableStateOf("") }
    var askDelete by remember { mutableStateOf<String?>(null) }
    var building by remember { mutableStateOf(false) }
    var buildResult by remember { mutableStateOf("") }
    var exportResult by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    Text("Variabel environment", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)

    Store.envVars.forEach { env ->
        val shown = env.key in Store.revealedKeys
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(env.key, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        if (shown) env.value else "••••••••",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = NzTextSecondary,
                    )
                }
                when {
                    shown -> TextButton(onClick = { Store.hide(env.key) }) { Text("Sembunyikan") }
                    askKey == env.key -> {
                        TextButton(onClick = { askKey = null }) { Text("Batal") }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = NzError),
                            onClick = {
                                Store.reveal(env.key)
                                askKey = null
                            },
                        ) {
                            Text("Ya, tampilkan")
                        }
                    }
                    else -> TextButton(onClick = { askKey = env.key }) { Text("Tampilkan") }
                }
            }
            when {
                editKey == env.key -> {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editValue,
                        onValueChange = { editValue = it },
                        label = { Text("Nilai baru (nilai lama tidak ditampilkan)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row {
                        TextButton(onClick = { editKey = null }) { Text("Batal") }
                        Button(
                            enabled = editName.isNotBlank(),
                            onClick = {
                                Store.updateEnv(env.key, editName, editValue)
                                editKey = null
                            },
                        ) {
                            Text("Simpan")
                        }
                    }
                }
                askDelete == env.key -> {
                    Row {
                        TextButton(onClick = { askDelete = null }) { Text("Batal") }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = NzError),
                            onClick = {
                                Store.removeEnv(env.key)
                                askDelete = null
                            },
                        ) {
                            Text("Ya, hapus")
                        }
                    }
                }
                else -> Row {
                    TextButton(onClick = {
                        editKey = env.key
                        editName = env.key
                        editValue = ""
                    }) { Text("Edit") }
                    TextButton(onClick = { askDelete = env.key }) { Text("Hapus") }
                }
            }
        }
    }

    StudioCard {
        Text("Tambah variabel", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        OutlinedTextField(
            value = newKey,
            onValueChange = { newKey = it },
            label = { Text("Nama, misalnya API_KEY") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = newValue,
            onValueChange = { newValue = it },
            label = { Text("Nilai") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = newKey.isNotBlank(),
            onClick = {
                Store.addEnv(newKey, newValue)
                newKey = ""
                newValue = ""
            },
        ) {
            Text("Tambah")
        }
    }

    Text("Build production", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
    Text(runtimeReason(runtime.status), style = MaterialTheme.typography.bodySmall, color = NzTextSecondary)
    Button(
        enabled = !building,
        onClick = {
            val project = Store.activeProject()
            if (project == null) {
                buildResult = "Pilih project dulu dari tab Project."
                return@Button
            }
            building = true
            buildResult = ""
            scope.launch {
                try {
                    buildResult = runtime.buildProject(project.id)
                        .fold({ it }, { "Gagal: ${it.message}" })
                } finally {
                    building = false
                }
            }
        },
    ) {
        Text(if (building) "Membangun..." else "Build project")
    }
    if (buildResult.isNotEmpty()) {
        Text(
            buildResult,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = NzTextSecondary,
        )
    }
    OutlinedButton(
        onClick = {
            val project = Store.activeProject()
            if (project == null) {
                exportResult = "Pilih project dulu dari tab Project."
                return@OutlinedButton
            }
            scope.launch {
                exportResult = withContext(Dispatchers.IO) {
                    runCatching { com.nayze.studio.data.Exporter.exportDist(context, project) }
                        .fold({ "Tersimpan: $it" }, { "Gagal: ${it.message}" })
                }
            }
        },
    ) {
        Text("Export ZIP")
    }
    if (exportResult.isNotEmpty()) {
        Text(
            exportResult,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = NzTextSecondary,
        )
    }
}
