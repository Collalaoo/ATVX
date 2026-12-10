package app.atvx.util

import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 Б"
    val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.size - 1) {
        value /= 1024.0
        idx++
    }
    val pattern = if (idx == 0) "%.0f %s" else "%.1f %s"
    return String.format(Locale.US, pattern, value, units[idx])
}

fun formatPercent(fraction: Float): String =
    String.format(Locale.US, "%.0f%%", (fraction.coerceIn(0f, 1f) * 100f))
