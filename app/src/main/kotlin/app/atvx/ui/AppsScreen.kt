package app.atvx.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.data.AppEntry
import app.atvx.data.AppPermission
import app.atvx.ui.components.LoadingBox
import app.atvx.ui.components.StateMessage

@Composable
fun AppsScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filtered = remember(vm.apps, query) {
        val q = query.trim()
        if (q.isBlank()) vm.apps
        else vm.apps.filter { it.packageName.contains(q, true) || it.label.contains(q, true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Пошук застосунків") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Очистити")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(vm.appsFilter == "user", { vm.refreshApps("user") }, { Text("Користувацькі") })
            FilterChip(vm.appsFilter == "system", { vm.refreshApps("system") }, { Text("Системні") })
            FilterChip(vm.appsFilter == "all", { vm.refreshApps("all") }, { Text("Усі") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.refreshApps() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Оновити")
            }
        }

        when {
            vm.appsLoading && vm.apps.isEmpty() -> LoadingBox()
            vm.appsError != null && vm.apps.isEmpty() -> StateMessage(
                icon = Icons.Filled.Apps,
                title = "Не вдалося отримати список",
                subtitle = vm.appsError!!,
                actionLabel = "Повторити",
                onAction = { vm.refreshApps() },
            )
            filtered.isEmpty() -> StateMessage(
                icon = Icons.Filled.Apps,
                title = "Порожньо",
                subtitle = "Нічого не знайдено.",
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    AppRow(
                        app = app,
                        menuOpen = menuFor == app.packageName,
                        onMenuOpen = { menuFor = app.packageName },
                        onMenuDismiss = { menuFor = null },
                        onAction = { action ->
                            menuFor = null
                            when (action) {
                                "permissions" -> vm.loadPermissions(app.packageName)
                                "downloadApk" -> vm.downloadApk(app.packageName)
                                "clearData", "uninstall" -> confirm = app.packageName to action
                                "open", "forceStop", "disable", "enable" -> vm.appAction(app.packageName, action)
                            }
                        },
                    )
                }
            }
        }
    }

    confirm?.let { (pkg, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (action == "uninstall") "Видалити застосунок?" else "Очистити дані?") },
            text = { Text(pkg) },
            confirmButton = {
                TextButton(onClick = {
                    vm.appAction(pkg, action)
                    confirm = null
                }) { Text("Так") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Скасувати") } },
        )
    }

    if (vm.permissionPkg != null) {
        PermissionsDialog(vm)
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onAction: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val letter = app.label.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Box(
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(letter, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label.ifBlank { app.packageName.substringAfterLast('.') },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(app.packageName)
                    if (app.versionName.isNotBlank()) append("  •  ${app.versionName}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = onMenuOpen) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Дії")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuDismiss) {
                DropdownMenuItem(text = { Text("Відкрити") }, onClick = { onAction("open") })
                DropdownMenuItem(text = { Text("Зупинити") }, onClick = { onAction("forceStop") })
                DropdownMenuItem(text = { Text("Вимкнути") }, onClick = { onAction("disable") })
                DropdownMenuItem(text = { Text("Увімкнути") }, onClick = { onAction("enable") })
                DropdownMenuItem(text = { Text("Дозволи") }, onClick = { onAction("permissions") })
                DropdownMenuItem(text = { Text("Очистити дані") }, onClick = { onAction("clearData") })
                DropdownMenuItem(text = { Text("Завантажити APK") }, onClick = { onAction("downloadApk") })
                DropdownMenuItem(text = { Text("Видалити") }, onClick = { onAction("uninstall") })
            }
        }
    }
}

@Composable
private fun PermissionsDialog(vm: AppViewModel) {
    val pkg = vm.permissionPkg ?: return
    AlertDialog(
        onDismissRequest = { vm.closePermissions() },
        title = { Text("Дозволи: $pkg", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            if (vm.permissionsLoading) {
                LoadingBox()
            } else {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                ) {
                    vm.permissions.forEach { perm ->
                        PermissionRow(perm) { granted ->
                            vm.setPermission(pkg, perm.name, granted)
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.closePermissions() }) { Text("Готово") } },
    )
}

@Composable
private fun PermissionRow(perm: AppPermission, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(perm.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = perm.granted, onCheckedChange = onChange)
    }
}
