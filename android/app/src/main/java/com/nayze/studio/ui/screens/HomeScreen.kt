package com.nayze.studio.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nayze.studio.R
import com.nayze.studio.data.Store
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.runtime.RuntimeStatus
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.components.ProjectRow
import com.nayze.studio.ui.components.StatusChip
import com.nayze.studio.ui.components.StudioCard
import com.nayze.studio.ui.components.runtimeReason
import com.nayze.studio.ui.theme.NzError
import com.nayze.studio.ui.theme.NzMagenta
import com.nayze.studio.ui.theme.NzPurple
import com.nayze.studio.ui.theme.NzSuccess
import com.nayze.studio.ui.theme.NzTextSecondary
import com.nayze.studio.ui.theme.NzWarning

@Composable
fun HomeScreen(
    runtime: NodeRuntime,
    onOpenProjects: () -> Unit,
    onOpenEditor: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                painter = painterResource(R.drawable.nayze_mark),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
            Text("Nayze Studio", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }

        HeroCard(onStart = onOpenProjects)
        RuntimeCard(runtime.status, runtime.nodeVersion) { scope.launch { runtime.ensureStarted() } }

        Text("Project terbaru", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        if (Store.projects.isEmpty()) {
            EmptyState("Belum ada project", "Mulai dari template di bawah.")
        } else {
            Store.projects.take(3).forEach { project ->
                ProjectRow(project) {
                    Store.selectProject(project)
                    onOpenEditor()
                }
            }
        }

        Text("Template", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Vite React", "Vite Vue", "Express", "Blank").chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { template ->
                        OutlinedButton(
                            onClick = {
                                Store.createProject(template)
                                onOpenEditor()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(template, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(NzPurple, NzMagenta)))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mulai project baru", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                "Buat dari template atau buka project yang sudah ada.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = NzPurple),
            ) {
                Text("Buka project")
            }
        }
    }
}

@Composable
private fun RuntimeCard(status: RuntimeStatus, version: String?, onCheck: () -> Unit) {
    StudioCard {
        Text("Runtime Node.js", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        when (status) {
            RuntimeStatus.NotIntegrated -> StatusChip("Belum terpasang", NzWarning)
            RuntimeStatus.Starting -> StatusChip("Memulai", NzWarning)
            RuntimeStatus.Ready -> StatusChip("Siap", NzSuccess)
            is RuntimeStatus.Failed -> StatusChip("Gagal", NzError)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (status == RuntimeStatus.Ready && version != null) "Node.js $version berjalan di dalam aplikasi." else runtimeReason(status),
            style = MaterialTheme.typography.bodySmall,
            color = NzTextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onCheck) { Text("Jalankan runtime") }
    }
}
