package app.atvx.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.ui.components.StateMessage

private val QUICK_COMMANDS = listOf(
    "getprop ro.product.model",
    "pm list packages -3",
    "df -h",
    "cat /proc/meminfo",
    "dumpsys battery",
    "wm size",
    "settings get global device_name",
    "input keyevent 26",
)

@Composable
fun ShellScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var input by remember { mutableStateOf("") }
    val scroll = rememberScrollState()

    LaunchedEffect(vm.shellOutput) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                "Оболонка пристрою",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (vm.shellRunning) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).padding(end = 8.dp))
            }
            IconButton(onClick = { vm.clearShell() }) {
                Icon(Icons.Filled.Delete, contentDescription = "Очистити")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (vm.shellOutput.isEmpty()) {
                StateMessage(
                    icon = Icons.Filled.Terminal,
                    title = "Готово до команд",
                    subtitle = "Виконайте будь-яку команду adb shell на телевізорі.",
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Text(
                        text = vm.shellOutput,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QUICK_COMMANDS.forEach { cmd ->
                AssistChip(
                    onClick = { input = cmd },
                    label = { Text(cmd, maxLines = 1) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(0.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("command…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    vm.runShell(input)
                    input = ""
                }),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                vm.runShell(input)
                input = ""
            }) {
                Icon(Icons.Filled.Send, contentDescription = "Виконати")
            }
        }
    }
}
