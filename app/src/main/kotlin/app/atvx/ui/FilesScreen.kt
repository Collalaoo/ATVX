package app.atvx.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import app.atvx.data.FileEntry
import app.atvx.ui.components.LoadingBox
import app.atvx.ui.components.StateMessage
import app.atvx.util.formatBytes

@Composable
fun FilesScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var showNewFolder by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<FileEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<FileEntry?>(null) }

    val pushLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.pushFile(it) }
    }
    val installLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.installApk(it) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.filesUp() }) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Вгору")
            }
            Text(
                vm.filesPath,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            )
            IconButton(onClick = { vm.openDir(vm.filesPath) }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Оновити")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(onClick = { pushLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Надіслати")
            }
            FilledTonalButton(onClick = { showNewFolder = true }) {
                Text("Нова тека")
            }
            FilledTonalButton(onClick = {
                installLauncher.launch(arrayOf("application/vnd.android.package-archive"))
            }) {
                Text("APK")
            }
        }

        when {
            vm.filesLoading && vm.files.isEmpty() -> LoadingBox()
            vm.filesError != null && vm.files.isEmpty() -> StateMessage(
                icon = Icons.Filled.Folder,
                title = "Немає доступу",
                subtitle = vm.filesError!!,
                actionLabel = "Повторити",
                onAction = { vm.openDir(vm.filesPath) },
            )
            vm.files.isEmpty() && !vm.filesLoading -> StateMessage(
                icon = Icons.Filled.Folder,
                title = "Порожня тека",
                subtitle = vm.filesPath,
                actionLabel = "Оновити",
                onAction = { vm.openDir(vm.filesPath) },
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
            ) {
                items(vm.files, key = { it.path }) { entry ->
                    FileRow(
                        entry = entry,
                        menuOpen = menuFor?.path == entry.path,
                        onOpen = {
                            if (entry.isDir) vm.openDir(entry.path) else menuFor = entry
                        },
                        onMenu = { menuFor = entry },
                        onDismiss = { menuFor = null },
                        onDownload = { menuFor = null; vm.downloadFile(entry) },
                        onDelete = { menuFor = null; confirmDelete = entry },
                    )
                }
            }
        }
    }

    if (showNewFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            title = { Text("Нова тека") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Назва") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.newFolder(name)
                    showNewFolder = false
                }) { Text("Створити") }
            },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("Скасувати") } },
        )
    }

    confirmDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Видалити?") },
            text = { Text(entry.path) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteEntry(entry)
                    confirmDelete = null
                }) { Text("Видалити") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Скасувати") } },
        )
    }
}

@Composable
private fun FileRow(
    entry: FileEntry,
    menuOpen: Boolean,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (entry.isDir) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                contentDescription = null,
                tint = if (entry.isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(entry.modified)
                    if (!entry.isDir) {
                        append(" • ")
                        append(formatBytes(entry.size))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Дії")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = onDismiss) {
                if (!entry.isDir) {
                    DropdownMenuItem(text = { Text("Завантажити") }, onClick = onDownload)
                }
                DropdownMenuItem(text = { Text("Видалити") }, onClick = onDelete)
            }
        }
    }
}
