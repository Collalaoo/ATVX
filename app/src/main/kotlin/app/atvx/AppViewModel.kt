package app.atvx

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.atvx.data.AdbManager
import app.atvx.data.AppEntry
import app.atvx.data.AppPermission
import app.atvx.data.AppSettings
import app.atvx.data.DeviceStats
import app.atvx.data.DeviceStore
import app.atvx.data.DiscoveredDevice
import app.atvx.data.FileEntry
import app.atvx.data.SavedDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface ConnState {
    data object Disconnected : ConnState
    data object Connecting : ConnState
    data class Connected(val device: SavedDevice) : ConnState
    data class Error(val message: String) : ConnState
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = DeviceStore(application)
    private val adb = AdbManager(application)
    private val app: Application get() = getApplication()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events: SharedFlow<String> = _events

    // ---------- global ----------

    var settings by mutableStateOf(store.loadSettings())
        private set

    var devices by mutableStateOf(store.loadDevices())
        private set

    var activeDevice by mutableStateOf<SavedDevice?>(null)
        private set

    var connection by mutableStateOf<ConnState>(ConnState.Disconnected)
        private set

    var screenWidth by mutableStateOf(1920)
        private set
    var screenHeight by mutableStateOf(1080)
        private set

    // ---------- discovery ----------

    var discovered by mutableStateOf<List<DiscoveredDevice>>(emptyList())
        private set
    var discovering by mutableStateOf(false)
        private set
    private val nsd by lazy { app.getSystemService(Context.NSD_SERVICE) as NsdManager }
    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()

    // ---------- dashboard ----------

    var stats by mutableStateOf<DeviceStats?>(null)
        private set
    var statsLoading by mutableStateOf(false)
        private set
    var statsError by mutableStateOf<String?>(null)
        private set

    // ---------- apps ----------

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var appsLoading by mutableStateOf(false)
        private set
    var appsError by mutableStateOf<String?>(null)
        private set
    var appsFilter by mutableStateOf("user")
        private set

    var permissionPkg by mutableStateOf<String?>(null)
        private set
    var permissions by mutableStateOf<List<AppPermission>>(emptyList())
        private set
    var permissionsLoading by mutableStateOf(false)
        private set

    // ---------- files ----------

    var filesPath by mutableStateOf("/sdcard")
        private set
    var files by mutableStateOf<List<FileEntry>>(emptyList())
        private set
    var filesLoading by mutableStateOf(false)
        private set
    var filesError by mutableStateOf<String?>(null)
        private set

    // ---------- shell ----------

    var shellOutput by mutableStateOf("")
        private set
    var shellRunning by mutableStateOf(false)
        private set
    val shellHistory = mutableStateListOf<String>()

    // ---------- screenshot ----------

    var screenshot by mutableStateOf<Bitmap?>(null)
        private set
    var screenshotPath by mutableStateOf<String?>(null)
        private set
    var screenshotLoading by mutableStateOf(false)
        private set

    // ---------- tools ----------

    var toolOutput by mutableStateOf<String?>(null)
        private set

    // ===========================================================
    // Connection
    // ===========================================================

    fun connect(device: SavedDevice) {
        if (connection is ConnState.Connecting) return
        activeDevice = device
        connection = ConnState.Connecting
        viewModelScope.launch {
            runCatching { io { adb.connect(device) } }
                .onSuccess {
                    connection = ConnState.Connected(device)
                    val updated = device.copy(lastConnected = System.currentTimeMillis())
                    activeDevice = updated
                    store.upsert(updated)
                    devices = store.loadDevices()
                    loadScreenSize()
                    refreshStats()
                    refreshApps(appsFilter)
                    openDir(filesPath)
                }
                .onFailure { e ->
                    connection = ConnState.Error(e.message ?: "Не вдалося підключитися")
                }
        }
    }

    fun disconnect() {
        viewModelScope.launch { io { adb.close() } }
        activeDevice = null
        connection = ConnState.Disconnected
        stats = null
        apps = emptyList()
        files = emptyList()
        screenshot = null
        screenshotPath = null
        toolOutput = null
        shellOutput = ""
    }

    fun retry() {
        activeDevice?.let { connect(it) }
    }

    // ===========================================================
    // Devices
    // ===========================================================

    fun addDevice(name: String, host: String, port: Int) {
        val cleanHost = host.trim().removePrefix("adb://")
        if (cleanHost.isBlank()) {
            message("Вкажіть IP-адресу")
            return
        }
        val device = SavedDevice(
            id = DeviceStore.newId(),
            name = name.trim().ifEmpty { cleanHost },
            host = cleanHost,
            port = port.coerceIn(1, 65535),
        )
        store.upsert(device)
        devices = store.loadDevices()
    }

    fun removeDevice(id: String) {
        store.remove(id)
        devices = store.loadDevices()
    }

    fun saveSettings(settings: AppSettings) {
        store.saveSettings(settings)
        this.settings = settings
    }

    // ===========================================================
    // Discovery
    // ===========================================================

    fun startDiscovery() {
        if (discovering) return
        discovered = emptyList()
        discovering = true
        // mDNS (works when the TV advertises _adb._tcp.)
        val types = listOf("_adb._tcp.", "_adb-tls-connect._tcp.")
        types.forEach { type ->
            val listener = buildDiscoveryListener()
            listeners.add(listener)
            runCatching { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener) }
        }
        // Subnet scan fallback: probe TCP 5555 on the local /24.
        viewModelScope.launch {
            runCatching { scanSubnet() }
            // keep "discovering" on for a moment so UI shows progress, then stop mDNS
            kotlinx.coroutines.delay(6000)
            stopDiscovery()
        }
    }

    fun stopDiscovery() {
        listeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
        listeners.clear()
        discovering = false
    }

    private suspend fun scanSubnet() = io {
        val local = localIpv4() ?: return@io
        val prefix = local.substringBeforeLast('.')
        val own = local.substringAfterLast('.').toIntOrNull() ?: -1
        kotlinx.coroutines.coroutineScope {
            (1..254).forEach { i ->
                if (i == own) return@forEach
                val host = "$prefix.$i"
                launch(Dispatchers.IO) {
                    val open = runCatching {
                        java.net.Socket().use { s -> s.connect(java.net.InetSocketAddress(host, 5555), 350) }
                    }.isSuccess
                    if (open) {
                        withContext(Dispatchers.Main) {
                            if (discovered.none { it.host == host && it.port == 5555 }) {
                                discovered = discovered + DiscoveredDevice(host = host, port = 5555, name = host)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun localIpv4(): String? {
        val wm = app.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
        val ip = wm?.connectionInfo?.ipAddress ?: 0
        if (ip != 0) {
            return listOf(ip and 0xff, (ip shr 8) and 0xff, (ip shr 16) and 0xff, (ip shr 24) and 0xff).joinToString(".")
        }
        return runCatching {
            java.net.NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }?.hostAddress
        }.getOrNull()
    }

    private fun buildDiscoveryListener(): NsdManager.DiscoveryListener =
        object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
            override fun onDiscoveryStarted(serviceType: String?) { viewModelScope.launch { discovering = true } }
            override fun onDiscoveryStopped(serviceType: String?) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                runCatching {
                    nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) {}
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val host = info.host?.hostAddress ?: return
                            viewModelScope.launch {
                                if (discovered.none { it.host == host && it.port == info.port }) {
                                    discovered = discovered + DiscoveredDevice(host = host, port = info.port, name = info.serviceName ?: host)
                                }
                            }
                        }
                    })
                }
            }
        }

    // ===========================================================
    // Dashboard
    // ===========================================================

    fun refreshStats() {
        if (statsLoading) return
        statsLoading = true
        statsError = null
        viewModelScope.launch {
            runCatching { io { adb.stats() } }
                .onSuccess { stats = it }
                .onFailure { statsError = it.message ?: "Помилка читання статистики" }
            statsLoading = false
        }
    }

    private fun loadScreenSize() {
        viewModelScope.launch {
            runCatching { io { adb.screenSize() } }.onSuccess { (w, h) ->
                screenWidth = w
                screenHeight = h
            }
        }
    }

    // ===========================================================
    // Apps
    // ===========================================================

    fun refreshApps(filter: String = appsFilter) {
        if (appsLoading) return
        appsFilter = filter
        appsLoading = true
        appsError = null
        viewModelScope.launch {
            runCatching { io { adb.listApps(filter) } }
                .onSuccess { apps = it }
                .onFailure { appsError = it.message ?: "Помилка завантаження списку" }
            appsLoading = false
        }
    }

    fun appAction(pkg: String, action: String) {
        viewModelScope.launch {
            val result = runCatching {
                io {
                    when (action) {
                        "open" -> adb.openApp(pkg)
                        "forceStop" -> adb.forceStop(pkg)
                        "disable" -> adb.setEnabled(pkg, false)
                        "enable" -> adb.setEnabled(pkg, true)
                        "clearData" -> adb.clearData(pkg)
                        "uninstall" -> adb.uninstall(pkg)
                        else -> ""
                    }
                }
            }
            result.onSuccess { message(it.trim().ifEmpty { "Готово" }) }
                .onFailure { message(it.message ?: "Помилка") }
            if (action in setOf("disable", "enable", "uninstall")) refreshApps()
        }
    }

    fun loadPermissions(pkg: String) {
        permissionPkg = pkg
        permissionsLoading = true
        viewModelScope.launch {
            runCatching { io { adb.permissions(pkg) } }
                .onSuccess { permissions = it }
                .onFailure { message(it.message ?: "Помилка читання дозволів") }
            permissionsLoading = false
        }
    }

    fun closePermissions() {
        permissionPkg = null
        permissions = emptyList()
    }

    fun setPermission(pkg: String, perm: String, grant: Boolean) {
        viewModelScope.launch {
            runCatching { io { if (grant) adb.grant(pkg, perm) else adb.revoke(pkg, perm) } }
                .onSuccess {
                    permissions = permissions.map {
                        if (it.name == perm) it.copy(granted = grant) else it
                    }
                }
                .onFailure { message(it.message ?: "Помилка зміни дозволу") }
        }
    }

    fun downloadApk(pkg: String) {
        viewModelScope.launch {
            val dir = File(app.getExternalFilesDir(null), "apks")
            runCatching { io { adb.downloadApk(pkg, File(dir, "$pkg.apk")) } }
                .onSuccess { message(it) }
                .onFailure { message(it.message ?: "Помилка завантаження") }
        }
    }

    // ===========================================================
    // Files
    // ===========================================================

    fun openDir(path: String) {
        filesPath = path
        filesLoading = true
        filesError = null
        viewModelScope.launch {
            runCatching { io { adb.listDir(path) } }
                .onSuccess { files = it }
                .onFailure { filesError = it.message ?: "Не вдалося прочитати каталог" }
            filesLoading = false
        }
    }

    fun filesUp() {
        val path = filesPath.trimEnd('/')
        if (path.isEmpty() || path == "/") return
        openDir(path.substringBeforeLast('/').ifEmpty { "/" })
    }

    fun newFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { io { adb.mkdir(filesPath, name.trim()) } }
                .onSuccess { openDir(filesPath) }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    fun deleteEntry(entry: FileEntry) {
        viewModelScope.launch {
            runCatching { io { adb.delete(entry.path) } }
                .onSuccess { openDir(filesPath) }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    fun downloadFile(entry: FileEntry) {
        viewModelScope.launch {
            val dir = File(app.getExternalFilesDir(null), "downloads")
            runCatching { io { adb.pull(entry.path, File(dir, entry.name)) } }
                .onSuccess { message(it) }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    fun pushFile(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                io {
                    val file = copyUriToCache(uri)
                    adb.push(file, if (filesPath == "/") "/${file.name}" else "$filesPath/${file.name}")
                }
            }
                .onSuccess { message(it); openDir(filesPath) }
                .onFailure { message(it.message ?: "Помилка надсилання") }
        }
    }

    fun installApk(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                io {
                    val file = copyUriToCache(uri)
                    adb.installApk(file)
                }
            }
                .onSuccess { message(it) }
                .onFailure { message(it.message ?: "Помилка встановлення") }
        }
    }

    // ===========================================================
    // Remote
    // ===========================================================

    fun sendKey(code: Int) {
        viewModelScope.launch {
            runCatching { io { adb.sendKey(code) } }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    fun sendText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching { io { adb.sendText(text) } }
                .onSuccess { message("Надіслано") }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    fun swipeRel(nx1: Float, ny1: Float, nx2: Float, ny2: Float) {
        swipeBy((nx2 - nx1) * screenWidth, (ny2 - ny1) * screenHeight)
    }

    fun swipeBy(dxPx: Float, dyPx: Float) {
        viewModelScope.launch {
            val w = screenWidth.coerceAtLeast(1)
            val h = screenHeight.coerceAtLeast(1)
            val cx = w / 2; val cy = h / 2
            val ex = (cx + (dxPx * 2.5f).toInt()).coerceIn(0, w - 1)
            val ey = (cy + (dyPx * 2.5f).toInt()).coerceIn(0, h - 1)
            runCatching { io { adb.swipe(cx, cy, ex, ey, 220) } }
                .onFailure { message(it.message ?: "Помилка") }
        }
    }

    // ===========================================================
    // Shell
    // ===========================================================

    fun runShell(command: String) {
        if (command.isBlank() || shellRunning) return
        shellRunning = true
        if (shellHistory.isEmpty() || shellHistory.last() != command) shellHistory.add(command)
        viewModelScope.launch {
            runCatching { io { adb.shellExit(command) } }
                .onSuccess { (out, code) ->
                    shellOutput = buildString {
                        append(shellOutput)
                        append("\n$ ")
                        append(command)
                        append("\n")
                        append(out)
                        if (code != 0) append("\n[exit $code]")
                    }.trimStart('\n')
                }
                .onFailure {
                    shellOutput = shellOutput + "\n$ " + command + "\n[помилка] " + (it.message ?: "")
                }
            shellRunning = false
        }
    }

    fun clearShell() {
        shellOutput = ""
    }

    // ===========================================================
    // Screenshot
    // ===========================================================

    fun takeScreenshot() {
        if (screenshotLoading) return
        screenshotLoading = true
        viewModelScope.launch {
            runCatching {
                io {
                    val dir = File(app.filesDir, "shots").apply { mkdirs() }
                    val dest = File(dir, "shot-${System.currentTimeMillis()}.png")
                    val path = adb.screenshot(dest)
                    val bmp = BitmapFactory.decodeFile(path)
                    path to bmp
                }
            }
                .onSuccess { (path, bmp) ->
                    screenshotPath = path
                    screenshot = bmp
                }
                .onFailure { message(it.message ?: "Помилка знімка") }
            screenshotLoading = false
        }
    }

    // ===========================================================
    // Tools
    // ===========================================================

    fun toolAction(action: String) {
        viewModelScope.launch {
            val result = runCatching {
                io {
                    when (action) {
                        "trimCaches" -> adb.trimCaches()
                        "reboot" -> adb.reboot("reboot")
                        "recovery" -> adb.reboot("reboot recovery")
                        "bootloader" -> adb.reboot("reboot bootloader")
                        "poweroff" -> adb.reboot("reboot -p")
                        else -> ""
                    }
                }
            }
            result.onSuccess { toolOutput = it.trim().ifEmpty { "Команду виконано" } }
                .onFailure { toolOutput = it.message ?: "Помилка" }
        }
    }

    // ===========================================================
    // Helpers / lifecycle
    // ===========================================================

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun message(text: String) {
        _events.tryEmit(text)
    }

    private fun copyUriToCache(uri: Uri): File {
        val name = queryName(uri) ?: "upload-${System.currentTimeMillis()}"
        val file = File(app.cacheDir, name)
        app.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IOException("Не вдалося прочитати файл")
        return file
    }

    private fun queryName(uri: Uri): String? {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx)
                }
            }
        return uri.lastPathSegment
    }

    override fun onCleared() {
        stopDiscovery()
        runCatching { adb.close() }
        super.onCleared()
    }
}
