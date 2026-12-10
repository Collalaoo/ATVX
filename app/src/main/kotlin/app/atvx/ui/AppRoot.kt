package app.atvx.ui

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.atvx.AppViewModel

@Composable
fun AtvxRoot(vm: AppViewModel) {
    val context = LocalContext.current
    LaunchedEffect(vm) {
        vm.events.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (vm.activeDevice == null) {
            DevicesScreen(vm)
        } else {
            DeviceScaffold(vm)
        }
    }
}
