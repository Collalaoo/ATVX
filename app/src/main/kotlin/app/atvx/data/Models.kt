package app.atvx.data

data class SavedDevice(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 5555,
    val lastConnected: Long = 0L,
)

data class AppSettings(
    val themeMode: String = "system",   // system | light | dark
    val dynamicColor: Boolean = true,
    val expressiveMotion: Boolean = true,
)

data class DiscoveredDevice(
    val host: String,
    val port: Int,
    val name: String,
)

data class DeviceStats(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdk: Int,
    val serial: String,
    val abi: String,
    val ip: String,
    val uptime: String,
    val cpuPercent: Float,
    val ramUsed: Long,
    val ramTotal: Long,
    val storageUsed: Long,
    val storageTotal: Long,
    val rxBytes: Long,
    val txBytes: Long,
) {
    val ramPercent: Float get() = if (ramTotal > 0) ramUsed.toFloat() / ramTotal else 0f
    val storagePercent: Float get() = if (storageTotal > 0) storageUsed.toFloat() / storageTotal else 0f
}

data class AppEntry(
    val packageName: String,
    val label: String = "",
    val isSystem: Boolean,
    val versionName: String = "",
)

data class AppPermission(
    val name: String,
    val label: String,
    val granted: Boolean,
)

data class FileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val perms: String,
    val modified: String,
)

enum class AppAction(val label: String) {
    OPEN("Відкрити"),
    FORCE_STOP("Зупинити"),
    DISABLE("Вимкнути"),
    ENABLE("Увімкнути"),
    CLEAR_DATA("Очистити дані"),
    PERMISSIONS("Дозволи"),
    DOWNLOAD_APK("Завантажити APK"),
    UNINSTALL("Видалити"),
}
