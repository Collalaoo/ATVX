package app.atvx.data

import android.content.Context
import dadb.AdbKeyPair
import dadb.Dadb
import dadb.InstallResult
import dadb.SyncResult
import java.io.File
import java.io.IOException

/**
 * Thin, thread-safe wrapper around a single direct ADB connection (dadb).
 * Every public method here performs blocking socket I/O and must be called
 * from a background dispatcher.
 */
class AdbManager(private val context: Context) {

    private val lock = Any()
    private var dadb: Dadb? = null

    var target: SavedDevice? = null
        private set

    val keyPair: AdbKeyPair by lazy { ensureKeys() }

    private fun ensureKeys(): AdbKeyPair {
        val dir = File(context.filesDir, "adb").apply { mkdirs() }
        val priv = File(dir, "adbkey")
        val pub = File(dir, "adbkey.pub")
        if (!priv.exists() || !pub.exists()) {
            AdbKeyPair.generate(priv, pub)
        }
        return AdbKeyPair.read(priv, pub)
    }

    @Throws(IOException::class)
    fun connect(device: SavedDevice) {
        synchronized(lock) {
            closeInternal()
            val d = Dadb.create(
                host = device.host,
                port = device.port,
                keyPair = keyPair,
                connectTimeout = 10_000,
                socketTimeout = 15_000,
                keepAlive = true,
            )
            val probe = runCatching { d.shell("echo __atvx_ok__") }
            if (probe.getOrNull()?.allOutput?.contains("__atvx_ok__") != true) {
                runCatching { d.close() }
                throw IOException(
                    probe.exceptionOrNull()?.message
                        ?: "Пристрій не відповів. Увімкніть налагодження по мережі та підтвердіть ключ на телевізорі."
                )
            }
            dadb = d
            target = device
        }
    }

    fun close() {
        synchronized(lock) { closeInternal() }
    }

    private fun closeInternal() {
        runCatching { dadb?.close() }
        dadb = null
        target = null
    }

    private fun conn(): Dadb = dadb ?: throw IOException("Немає з'єднання")

    fun shell(command: String): String = synchronized(lock) {
        conn().shell(command).allOutput
    }

    fun shellExit(command: String): Pair<String, Int> = synchronized(lock) {
        val r = conn().shell(command)
        r.allOutput to r.exitCode
    }

    // ---------- remote control ----------

    fun sendKey(code: Int) {
        shell("input keyevent $code")
    }

    fun sendText(text: String) {
        val escaped = text.replace(" ", "%s").replace("'", "\\'")
        shell("input text '$escaped'")
    }

    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int = 200) {
        shell("input swipe $x1 $y1 $x2 $y2 $durationMs")
    }

    fun screenSize(): Pair<Int, Int> {
        val out = shell("wm size")
        val m = Regex("(\\d+)x(\\d+)").find(out)
        return if (m != null) {
            (m.groupValues[1].toIntOrNull() ?: 1920) to (m.groupValues[2].toIntOrNull() ?: 1080)
        } else {
            1920 to 1080
        }
    }

    // ---------- apps ----------

    fun listApps(filter: String): List<AppEntry> {
        val user = shell("pm list packages -3").pkgSet()
        val all = when (filter) {
            "user" -> user.toList()
            "system" -> shell("pm list packages -s").pkgSet().toList()
            else -> shell("pm list packages").pkgSet().toList()
        }
        val labels = runCatching { resolveLabels(all) }.getOrDefault(emptyMap())
        return all.map { pkg ->
            val info = labels[pkg]
            AppEntry(
                packageName = pkg,
                label = info?.first?.ifBlank { pkg.substringAfterLast('.') } ?: pkg.substringAfterLast('.'),
                isSystem = pkg !in user,
                versionName = info?.second ?: "",
            )
        }.sortedBy { it.label.lowercase() }
    }

    private fun String.pkgSet(): Set<String> = lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("package:") }
        .map { it.removePrefix("package:").trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    private fun resolveLabels(pkgs: List<String>): Map<String, Pair<String, String>> {
        if (pkgs.isEmpty()) return emptyMap()
        // One shell round trip: print label+version per package. Fast enough for ~200 apps.
        val script = buildString {
            append("for p in ")
            append(pkgs.joinToString(" ") { q(it) })
            append("; do echo \"__PKG__:\$p\"; dumpsys package \"\$p\" | grep -m1 -e versionName= -e 'application-label:' -e 'application-label-uk:' -e 'application-label-ru:' -e 'application-label-en:'; done")
        }
        val out = shell(script)
        val map = mutableMapOf<String, Pair<String, String>>()
        var cur: String? = null
        var label = ""
        var ver = ""
        fun commit() { val p = cur ?: return; if (p.isNotEmpty()) map[p] = label to ver }
        out.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("__PKG__:") -> {
                    commit(); cur = line.removePrefix("__PKG__:").trim(); label = ""; ver = ""
                }
                line.startsWith("versionName=") && ver.isEmpty() -> ver = line.removePrefix("versionName=").trim()
                line.contains("application-label:") && label.isEmpty() ->
                    label = line.substringAfter("application-label:").trim()
                line.contains("application-label-uk:") && label.isEmpty() ->
                    label = line.substringAfter("application-label-uk:").trim()
                line.contains("application-label-ru:") && label.isEmpty() ->
                    label = line.substringAfter("application-label-ru:").trim()
                line.contains("application-label-en:") && label.isEmpty() ->
                    label = line.substringAfter("application-label-en:").trim()
            }
        }
        commit()
        return map
    }

    fun appPath(pkg: String): String {
        val out = shell("pm path $pkg")
        return out.lineSequence()
            .firstOrNull { it.startsWith("package:") }
            ?.removePrefix("package:")
            ?.trim()
            ?: throw IOException("Не знайдено APK для $pkg")
    }

    fun openApp(pkg: String): String =
        shell("monkey -p $pkg -c android.intent.category.LAUNCHER 1")

    fun forceStop(pkg: String): String = shell("am force-stop $pkg")

    fun setEnabled(pkg: String, enabled: Boolean): String =
        if (enabled) shell("pm enable $pkg") else shell("pm disable-user --user 0 $pkg")

    fun clearData(pkg: String): String = shell("pm clear $pkg")

    fun uninstall(pkg: String): String = shell("pm uninstall $pkg")

    fun grant(pkg: String, perm: String): String = shell("pm grant $pkg $perm")

    fun revoke(pkg: String, perm: String): String = shell("pm revoke $pkg $perm")

    fun permissions(pkg: String): List<AppPermission> {
        val dump = shell("dumpsys package $pkg")
        return RUNTIME_PERMISSIONS.map { (perm, label) ->
            val granted = Regex(Regex.escape(perm) + ":\\s*granted=(true|false)")
                .find(dump)?.groupValues?.get(1) == "true"
            AppPermission(perm, label, granted)
        }
    }

    fun downloadApk(pkg: String, dest: File): String = synchronized(lock) {
        val path = appPath(pkg)
        dest.parentFile?.mkdirs()
        when (val r = conn().pull(dest, path)) {
            is SyncResult.Success -> "Збережено: ${dest.absolutePath}"
            is SyncResult.Failure -> "Помилка: ${r.reason}"
        }
    }

    fun installApk(file: File): String = synchronized(lock) {
        when (val r = conn().install(file)) {
            is InstallResult.Success -> "Встановлено: ${file.name}"
            is InstallResult.Failure -> "Помилка встановлення: ${r.reason}"
        }
    }

    // ---------- files ----------

    fun listDir(path: String): List<FileEntry> {
        val base = path.trimEnd('/').ifEmpty { "/" }
        val out = shell("ls -laL ${q(base)} 2>/dev/null || ls -la ${q(base)}")
        val re = Regex("^([bcdlps-][rwxstST-]{9})\\s+\\S+\\s+\\S+\\s+\\S+\\s+(\\d+)\\s+(.{10,16})\\s+(.*)$")
        val simple = Regex("^([bcdlps-][rwxstST-]{9})\\s+\\d+\\s+\\S+\\s+\\S+\\s+(\\d+)\\s+(\\S+\\s+\\S+\\s+\\S+)\\s+(.*)$")
        return out.lineSequence()
            .map { it.trimEnd() }
            .filter { it.isNotEmpty() && !it.startsWith("total ") && !it.startsWith("ls:") }
            .mapNotNull { line ->
                val m = simple.find(line) ?: re.find(line)
                if (m == null) return@mapNotNull null
                var name = m.groupValues[4].trim()
                if (name == "." || name == "..") return@mapNotNull null
                if (name.contains(" -> ")) name = name.substringBefore(" -> ").trim()
                val isDir = m.groupValues[1].startsWith("d")
                FileEntry(
                    name = name,
                    path = if (base == "/") "/$name" else "$base/$name",
                    isDir = isDir,
                    size = m.groupValues[2].toLongOrNull() ?: 0L,
                    perms = m.groupValues[1],
                    modified = m.groupValues[3].trim(),
                )
            }
            .sortedWith(compareByDescending<FileEntry> { it.isDir }.thenBy { it.name.lowercase() })
            .toList()
    }

    fun mkdir(parent: String, name: String): String =
        shell("mkdir -p ${q(join(parent, name))}")

    fun delete(path: String): String = shell("rm -rf ${q(path)}")

    fun push(local: File, remotePath: String): String = synchronized(lock) {
        when (val r = conn().push(local, remotePath, 420, local.lastModified())) {
            is SyncResult.Success -> "Надіслано: $remotePath"
            is SyncResult.Failure -> "Помилка: ${r.reason}"
        }
    }

    fun pull(remotePath: String, dest: File): String = synchronized(lock) {
        dest.parentFile?.mkdirs()
        when (val r = conn().pull(dest, remotePath)) {
            is SyncResult.Success -> "Збережено: ${dest.absolutePath}"
            is SyncResult.Failure -> "Помилка: ${r.reason}"
        }
    }

    // ---------- screenshot ----------

    fun screenshot(dest: File): String = synchronized(lock) {
        val d = conn()
        d.shell("screencap -p /data/local/tmp/atvx_shot.png")
        dest.parentFile?.mkdirs()
        val result = when (val r = d.pull(dest, "/data/local/tmp/atvx_shot.png")) {
            is SyncResult.Success -> dest.absolutePath
            is SyncResult.Failure -> throw IOException(r.reason)
        }
        d.shell("rm -f /data/local/tmp/atvx_shot.png")
        result
    }

    // ---------- stats ----------

    fun stats(): DeviceStats {
        val props = shell("getprop")
        fun prop(key: String): String =
            Regex("\\[$key\\]: \\[(.*?)]").find(props)?.groupValues?.get(1) ?: ""

        val mem = shell("cat /proc/meminfo")
        val memTotalKb = Regex("MemTotal:\\s+(\\d+)").find(mem)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val memAvailKb = Regex("MemAvailable:\\s+(\\d+)").find(mem)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

        val df = shell("df -k /data")
        var storageTotal = 0L
        var storageUsed = 0L
        df.lineSequence().forEach { line ->
            val t = line.trim().split(Regex("\\s+"))
            if (t.size >= 6 && t[1].toLongOrNull() != null && t[2].toLongOrNull() != null) {
                storageTotal = t[1].toLong() * 1024
                storageUsed = t[2].toLong() * 1024
            }
        }

        val cpuDump = shell("dumpsys cpuinfo")
        val cpu = Regex("([\\d.]+)% TOTAL").find(cpuDump)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f

        val net = shell("cat /proc/net/dev")
        var rx = 0L
        var tx = 0L
        net.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx < 0) return@forEach
            val iface = line.substring(0, idx).trim()
            if (iface == "lo" || iface == "Inter-|" || iface.startsWith("face")) return@forEach
            val cols = line.substring(idx + 1).trim().split(Regex("\\s+"))
            if (cols.size >= 9) {
                rx += cols[0].toLongOrNull() ?: 0L
                tx += cols[8].toLongOrNull() ?: 0L
            }
        }

        val route = shell("ip route get 1.1.1.1 2>/dev/null")
        val ip = Regex("src (\\d+\\.\\d+\\.\\d+\\.\\d+)").find(route)?.groupValues?.get(1)
            ?: prop("dhcp.wlan0.ipaddress")

        val uptimeSec = shell("cat /proc/uptime")
            .trim().substringBefore(' ').toDoubleOrNull() ?: 0.0

        return DeviceStats(
            model = prop("ro.product.model").ifEmpty { "Android TV" },
            manufacturer = prop("ro.product.manufacturer"),
            androidVersion = prop("ro.build.version.release"),
            sdk = prop("ro.build.version.sdk").toIntOrNull() ?: 0,
            serial = prop("ro.serialno"),
            abi = prop("ro.product.cpu.abi"),
            ip = ip,
            uptime = formatUptime(uptimeSec.toLong()),
            cpuPercent = cpu,
            ramUsed = (memTotalKb - memAvailKb).coerceAtLeast(0) * 1024,
            ramTotal = memTotalKb * 1024,
            storageUsed = storageUsed,
            storageTotal = storageTotal,
            rxBytes = rx,
            txBytes = tx,
        )
    }

    // ---------- tools ----------

    fun trimCaches(): String = shell("pm trim-caches 500G")

    fun reboot(command: String): String = shell(command)

    // ---------- helpers ----------

    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    private fun join(parent: String, name: String): String =
        if (parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"

    private fun formatUptime(totalSec: Long): String {
        val d = totalSec / 86_400
        val h = (totalSec % 86_400) / 3_600
        val m = (totalSec % 3_600) / 60
        return buildString {
            if (d > 0) append("${d}д ")
            if (d > 0 || h > 0) append("${h}г ")
            append("${m}х")
        }
    }

    companion object {
        val RUNTIME_PERMISSIONS = listOf(
            "android.permission.CAMERA" to "Камера",
            "android.permission.RECORD_AUDIO" to "Мікрофон",
            "android.permission.ACCESS_FINE_LOCATION" to "Точна геолокація",
            "android.permission.ACCESS_COARSE_LOCATION" to "Приблизна геолокація",
            "android.permission.READ_CONTACTS" to "Контакти",
            "android.permission.WRITE_CONTACTS" to "Зміна контактів",
            "android.permission.READ_CALENDAR" to "Календар",
            "android.permission.WRITE_CALENDAR" to "Зміна календаря",
            "android.permission.READ_SMS" to "SMS",
            "android.permission.SEND_SMS" to "Надсилання SMS",
            "android.permission.CALL_PHONE" to "Дзвінки",
            "android.permission.READ_PHONE_STATE" to "Стан телефону",
            "android.permission.BODY_SENSORS" to "Датчики тіла",
            "android.permission.READ_EXTERNAL_STORAGE" to "Читання файлів",
            "android.permission.WRITE_EXTERNAL_STORAGE" to "Запис файлів",
            "android.permission.POST_NOTIFICATIONS" to "Сповіщення",
        )
    }
}
