package com.nayze.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.findStartDestination
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.runtime.NodeRuntimeStub
import com.nayze.studio.ui.screens.EditorScreen
import com.nayze.studio.ui.screens.HomeScreen
import com.nayze.studio.ui.screens.PreviewScreen
import com.nayze.studio.ui.screens.ProjectsScreen
import com.nayze.studio.ui.screens.ToolsScreen

enum class Destination(val route: String, val label: String, val icon: Int) {
    HOME("home", "Beranda", R.drawable.home),
    PROJECTS("projects", "Project", R.drawable.folder),
    EDITOR("editor", "Editor", R.drawable.code_file),
    PREVIEW("preview", "Preview", R.drawable.browser_preview),
    TOOLS("tools", "Tools", R.drawable.sliders),
}

@Composable
fun NayzeApp() {
    val runtime: NodeRuntime = NodeRuntimeStub
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentRoute == dest.route,
                        onClick = {
                            nav.navigate(dest.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Image(
                                painter = painterResource(dest.icon),
                                contentDescription = dest.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = nav,
            startDestination = Destination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.HOME.route) {
                HomeScreen(
                    runtime = runtime,
                    onOpenProjects = { nav.navigate(Destination.PROJECTS.route) },
                    onOpenEditor = { nav.navigate(Destination.EDITOR.route) },
                )
            }
            composable(Destination.PROJECTS.route) {
                ProjectsScreen(onOpenEditor = { nav.navigate(Destination.EDITOR.route) })
            }
            composable(Destination.EDITOR.route) {
                EditorScreen(
                    runtime = runtime,
                    onOpenPreview = { nav.navigate(Destination.PREVIEW.route) },
                )
            }
            composable(Destination.PREVIEW.route) {
                PreviewScreen(runtime = runtime)
            }
            composable(Destination.TOOLS.route) {
                ToolsScreen(runtime = runtime)
            }
        }
    }
}
