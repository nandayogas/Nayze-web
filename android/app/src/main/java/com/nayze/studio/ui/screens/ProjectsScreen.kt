package com.nayze.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nayze.studio.data.Store
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.components.ProjectRow

@Composable
fun ProjectsScreen(onOpenEditor: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Project", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)

        Button(onClick = {
            Store.createProject("Blank")
            onOpenEditor()
        }) {
            Text("Project baru")
        }

        if (Store.projects.isEmpty()) {
            EmptyState("Belum ada project", "Buat project baru untuk mulai.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Store.projects, key = { it.id }) { project ->
                    ProjectRow(project) {
                        Store.selectProject(project)
                        onOpenEditor()
                    }
                }
            }
        }
    }
}
