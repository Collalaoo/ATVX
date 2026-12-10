package app.atvx.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.ConnState
import app.atvx.ui.components.LoadingBox
import app.atvx.ui.components.StateMessage

private enum class Section(val label: String, val icon: ImageVector) {
    Dashboard("Огляд", Icons.Filled.Dashboard),
    Apps("Застосунки", Icons.Filled.Apps),
    Files("Файли", Icons.Filled.Folder),
    Remote("Пульт", Icons.Filled.Keyboard),
    Shell("Shell", Icons.Filled.Terminal),
    Tools("Інструменти", Icons.Filled.Build),
}

@Composable
fun DeviceScaffold(vm: AppViewModel) {
    var section by remember { mutableStateOf(Section.Dashboard) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        if (wide) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail {
                    Spacer(Modifier.height(12.dp))
                    Section.entries.forEach { s ->
                        NavigationRailItem(
                            selected = section == s,
                            onClick = { section = s },
                            icon = { Icon(s.icon, contentDescription = s.label) },
                            label = { Text(s.label) },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    DeviceTopBar(vm)
                    SectionBody(section, vm, Modifier.fillMaxSize())
                }
            }
        } else {
            Scaffold(
                topBar = { DeviceTopBar(vm) },
                bottomBar = {
                    NavigationBar {
                        Section.entries.forEach { s ->
                            NavigationBarItem(
                                selected = section == s,
                                onClick = { section = s },
                                icon = { Icon(s.icon, contentDescription = s.label) },
                                label = { Text(s.label, maxLines = 1, overflow = TextOverflow.Visible) },
                            )
                        }
                    }
                },
            ) { padding ->
                Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                    SectionBody(section, vm, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceTopBar(vm: AppViewModel) {
    val status = when (vm.connection) {
        ConnState.Connecting -> "Підключення…"
        is ConnState.Connected -> "Онлайн"
        is ConnState.Error -> "Помилка з'єднання"
        else -> "Офлайн"
    }
    TopAppBar(
        title = {
            Column {
                Text(
                    vm.activeDevice?.name ?: "ATVX",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (vm.connection) {
                        is ConnState.Connected -> MaterialTheme.colorScheme.secondary
                        is ConnState.Error -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        },
        actions = {
            IconButton(onClick = { if (vm.connection is ConnState.Error) vm.retry() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Перепідключити")
            }
            IconButton(onClick = { vm.disconnect() }) {
                Icon(Icons.Filled.Close, contentDescription = "Від'єднатися")
            }
        },
    )
}

@Composable
private fun SectionBody(section: Section, vm: AppViewModel, modifier: Modifier) {
    when (val state = vm.connection) {
        ConnState.Connecting -> Box(modifier) { LoadingBox() }
        is ConnState.Error -> Box(modifier) {
            StateMessage(
                icon = Icons.Filled.Refresh,
                title = "Немає з'єднання",
                subtitle = state.message,
                actionLabel = "Спробувати ще раз",
                onAction = { vm.retry() },
            )
        }
        is ConnState.Connected -> when (section) {
            Section.Dashboard -> DashboardScreen(vm, modifier)
            Section.Apps -> AppsScreen(vm, modifier)
            Section.Files -> FilesScreen(vm, modifier)
            Section.Remote -> RemoteScreen(vm, modifier)
            Section.Shell -> ShellScreen(vm, modifier)
            Section.Tools -> ToolsScreen(vm, modifier)
        }
        ConnState.Disconnected -> Box(modifier) {
            StateMessage(
                icon = Icons.Filled.Refresh,
                title = "Від'єднано",
                subtitle = "Підключіться до пристрою знову.",
                actionLabel = "Повернутися",
                onAction = { vm.disconnect() },
            )
        }
    }
}
