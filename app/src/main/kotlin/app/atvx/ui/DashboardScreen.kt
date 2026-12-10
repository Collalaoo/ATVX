package app.atvx.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.data.DeviceStats
import app.atvx.ui.components.InfoRow
import app.atvx.ui.components.LabeledBar
import app.atvx.ui.components.LoadingBox
import app.atvx.ui.components.SectionTitle
import app.atvx.ui.components.StateMessage
import app.atvx.util.formatBytes
import app.atvx.util.formatPercent

@Composable
fun DashboardScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val stats = vm.stats
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Огляд системи", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { vm.refreshStats() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Оновити")
            }
        }

        when {
            stats == null && vm.statsLoading -> LoadingBox()
            stats == null -> StateMessage(
                icon = Icons.Filled.Info,
                title = "Немає даних",
                subtitle = vm.statsError ?: "Натисніть оновити.",
                actionLabel = "Оновити",
                onAction = { vm.refreshStats() },
            )
            else -> {
                DeviceInfoCard(stats)
                SectionTitle("Навантаження")
                MetricCard(
                    icon = Icons.Filled.Speed,
                    title = "Процесор",
                    primary = formatPercent(stats.cpuPercent / 100f),
                ) {
                    LabeledBar("Завантаження CPU", formatPercent(stats.cpuPercent / 100f), stats.cpuPercent / 100f)
                }
                MetricCard(
                    icon = Icons.Filled.Memory,
                    title = "Оперативна пам'ять",
                    primary = "${formatBytes(stats.ramUsed)} / ${formatBytes(stats.ramTotal)}",
                ) {
                    LabeledBar("RAM", formatPercent(stats.ramPercent), stats.ramPercent)
                }
                MetricCard(
                    icon = Icons.Filled.Storage,
                    title = "Накопичувач",
                    primary = "${formatBytes(stats.storageUsed)} / ${formatBytes(stats.storageTotal)}",
                ) {
                    LabeledBar("Диск", formatPercent(stats.storagePercent), stats.storagePercent)
                }
                MetricCard(
                    icon = Icons.Filled.Wifi,
                    title = "Мережа",
                    primary = stats.ip.ifEmpty { "—" },
                ) {
                    InfoRow("Отримано", formatBytes(stats.rxBytes))
                    InfoRow("Передано", formatBytes(stats.txBytes))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DeviceInfoCard(stats: DeviceStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stats.model.ifEmpty { "Android TV" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                listOf(stats.manufacturer, "Android ${stats.androidVersion} (SDK ${stats.sdk})")
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(12.dp))
            InfoRow("IP", stats.ip)
            InfoRow("Серійний номер", stats.serial)
            InfoRow("ABI", stats.abi)
            InfoRow("Час роботи", stats.uptime)
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    title: String,
    primary: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(primary, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
