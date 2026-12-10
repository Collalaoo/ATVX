package app.atvx.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.atvx.AppViewModel
import app.atvx.ui.components.SectionTitle

private object Key {
    const val UP = 19
    const val DOWN = 20
    const val LEFT = 21
    const val RIGHT = 22
    const val CENTER = 23
    const val BACK = 4
    const val HOME = 3
    const val MENU = 82
    const val POWER = 26
    const val VOL_UP = 24
    const val VOL_DOWN = 25
    const val VOL_MUTE = 164
    const val PLAY_PAUSE = 85
    const val NEXT = 87
    const val PREV = 88
    const val FF = 90
    const val REW = 89
}

@Composable
fun RemoteScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Введіть текст для TV") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            trailingIcon = {
                IconButton(onClick = {
                    vm.sendText(text)
                    text = ""
                }) { Icon(Icons.Filled.Send, contentDescription = "Надіслати") }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        SectionTitle("Живлення та звук")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RemoteButton(Icons.Filled.PowerSettingsNew, "Живлення") { vm.sendKey(Key.POWER) }
            RemoteButton(Icons.Filled.VolumeMute, "Без звуку") { vm.sendKey(Key.VOL_MUTE) }
            RemoteButton(Icons.Filled.VolumeDown, "Тихіше") { vm.sendKey(Key.VOL_DOWN) }
            RemoteButton(Icons.Filled.VolumeUp, "Гучніше") { vm.sendKey(Key.VOL_UP) }
        }

        SectionTitle("Навігація")
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RemoteButton(Icons.Filled.KeyboardArrowUp, "Вгору") { vm.sendKey(Key.UP) }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                RemoteButton(Icons.Filled.KeyboardArrowLeft, "Вліво") { vm.sendKey(Key.LEFT) }
                FilledIconButton(
                    onClick = { vm.sendKey(Key.CENTER) },
                    modifier = Modifier.size(72.dp),
                ) {
                    Text("OK", style = MaterialTheme.typography.titleMedium)
                }
                RemoteButton(Icons.Filled.KeyboardArrowRight, "Вправо") { vm.sendKey(Key.RIGHT) }
            }
            RemoteButton(Icons.Filled.KeyboardArrowDown, "Вниз") { vm.sendKey(Key.DOWN) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RemoteButton(Icons.Filled.KeyboardReturn, "Назад") { vm.sendKey(Key.BACK) }
            RemoteButton(Icons.Filled.Home, "Додому") { vm.sendKey(Key.HOME) }
            RemoteButton(Icons.Filled.Menu, "Меню") { vm.sendKey(Key.MENU) }
        }

        SectionTitle("Медіа")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RemoteButton(Icons.Filled.SkipPrevious, "Попередній") { vm.sendKey(Key.PREV) }
            RemoteButton(Icons.Filled.FastRewind, "Перемотати назад") { vm.sendKey(Key.REW) }
            FilledIconButton(onClick = { vm.sendKey(Key.PLAY_PAUSE) }, modifier = Modifier.size(60.dp)) {
                Text("⏯", style = MaterialTheme.typography.titleMedium)
            }
            RemoteButton(Icons.Filled.FastForward, "Перемотати вперед") { vm.sendKey(Key.FF) }
            RemoteButton(Icons.Filled.SkipNext, "Наступний") { vm.sendKey(Key.NEXT) }
        }

        SectionTitle("Тачпад")
        Text(
            "Свайп — рух. Тап — OK. Кнопки нижче дублюють, якщо жест не спрацьовує.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Touchpad(
            onSwipe = { dx, dy -> vm.swipeBy(dx, dy) },
            onTap = { vm.sendKey(Key.CENTER) },
            modifier = Modifier.fillMaxWidth().height(220.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            RemoteButton(Icons.Filled.KeyboardArrowLeft, "Вліво") { vm.sendKey(Key.LEFT) }
            RemoteButton(Icons.Filled.KeyboardArrowUp, "Вгору") { vm.sendKey(Key.UP) }
            FilledIconButton(onClick = { vm.sendKey(Key.CENTER) }, modifier = Modifier.size(60.dp)) { Text("OK") }
            RemoteButton(Icons.Filled.KeyboardArrowDown, "Вниз") { vm.sendKey(Key.DOWN) }
            RemoteButton(Icons.Filled.KeyboardArrowRight, "Вправо") { vm.sendKey(Key.RIGHT) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RemoteButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(60.dp)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun Touchpad(
    onSwipe: (Float, Float) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Touchpad: drag = swipe on TV (scaled to screen), tap = OK.
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.extraLarge)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() })
            }
            .pointerInput(Unit) {
                var total = Offset.Zero
                var moved = false
                detectDragGestures(
                    onDragStart = { total = Offset.Zero; moved = false },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        moved = moved || kotlin.math.abs(total.x) > 24f || kotlin.math.abs(total.y) > 24f
                    },
                    onDragEnd = { if (moved) onSwipe(total.x, total.y) },
                    onDragCancel = { total = Offset.Zero; moved = false },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("TOUCHPAD", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
