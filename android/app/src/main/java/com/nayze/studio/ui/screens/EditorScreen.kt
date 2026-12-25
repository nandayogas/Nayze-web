package com.nayze.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nayze.studio.data.LogType
import com.nayze.studio.data.Store
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.theme.NzError
import com.nayze.studio.ui.theme.NzSurface
import com.nayze.studio.ui.theme.NzTextSecondary
import kotlinx.coroutines.launch

@Composable
fun EditorScreen(runtime: NodeRuntime, onOpenPreview: () -> Unit) {
    val project = Store.activeProject()
    if (project == null) {
        EmptyState("Belum ada project aktif", "Buka project dari tab Beranda atau Project.")
        return
    }

    val file = project.files.firstOrNull { it.path == Store.activeFile } ?: project.files.first()
    val selectedIndex = project.files.indexOfFirst { it.path == file.path }.coerceAtLeast(0)
    var text by remember(project.id, file.path) { mutableStateOf(file.content) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(project.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)

        ScrollableTabRow(selectedTabIndex = selectedIndex, edgePadding = 0.dp) {
            project.files.forEach { f ->
                Tab(
                    selected = f.path == file.path,
                    onClick = { Store.activeFile = f.path },
                    text = { Text(f.path) },
                )
            }
        }

        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                Store.saveFile(project, file.path, it)
            },
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onBackground,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(NzSurface)
                .padding(12.dp),
        )

        Text(
            "Perubahan disimpan otomatis.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Store.logs.firstOrNull()?.let { line ->
            Text(
                line.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (line.type == LogType.ERROR) NzError else NzTextSecondary,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { Store.saveAll(project) }) {
                Text("Simpan")
            }
            Button(onClick = {
                scope.launch {
                    runtime.startDevServer(project.id)
                        .onSuccess { url ->
                            Store.previewUrl = url
                            onOpenPreview()
                        }
                        .onFailure { e ->
                            Store.log(LogType.ERROR, "Jalankan gagal: ${e.message}")
                        }
                }
            }) {
                Text("Jalankan")
            }
        }
    }
}
