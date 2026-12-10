package app.atvx.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.ui.components.SectionTitle

private data class Tool(val action: String, val title: String, val subtitle: String, val icon: ImageVector, val confirm: String?)

private val TOOLS = listOf(
    Tool("trimCaches", "Очистити кеші застосунків", "pm trim-caches — звільняє місце без видалення даних", Icons.Filled.DeleteSweep, null),
    Tool("reboot", "Перезавантажити", "Звичайне перезавантаження пристрою", Icons.Filled.RestartAlt, "Перезавантажити TV?"),
    Tool("recovery", "Перезавантаження в Recovery", "adb reboot recovery", Icons.Filled.Refresh, "Завантажитися в Recovery?"),
    Tool("bootloader", "Перезавантаження в Bootloader", "adb reboot bootloader", Icons.Filled.Build, "Завантажитися в Bootloader?"),
    Tool("poweroff", "Вимкнути живлення", "adb reboot -p", Icons.Filled.PowerSettingsNew, "Вимкнути TV?"),
)

@Composable
fun ToolsScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var confirm by remember { mutableStateOf<Tool?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Дії виконуються через adb shell. Частина з них потребує відповідних прав на телевізорі.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle("Інструменти")
        TOOLS.forEach { tool ->
            ToolCard(tool) {
                if (tool.confirm != null) confirm = tool else vm.toolAction(tool.action)
            }
        }

        ResultCard(vm.toolOutput)

        SectionTitle("Знімок екрана")
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Button(
                    onClick = { vm.takeScreenshot() },
                    enabled = !vm.screenshotLoading,
                ) {
                    Text(if (vm.screenshotLoading) "Робимо знімок…" else "Зробити знімок")
                }
                vm.screenshot?.let { bmp ->
                    Spacer(Modifier.height(12.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Знімок екрана телевізора",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                    )
                }
                vm.screenshotPath?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    confirm?.let { tool ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tool.confirm ?: tool.title) },
            text = { Text(tool.subtitle) },
            confirmButton = {
                TextButton(onClick = {
                    vm.toolAction(tool.action)
                    confirm = null
                }) { Text("Так") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Скасувати") } },
        )
    }
}

@Composable
private fun ToolCard(tool: Tool, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(tool.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(tool.title, style = MaterialTheme.typography.bodyLarge)
                Text(tool.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ResultCard(output: String?) {
    if (output.isNullOrBlank()) return
    SectionTitle("Результат")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Text(
            text = output,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(12.dp),
        )
    }
}
