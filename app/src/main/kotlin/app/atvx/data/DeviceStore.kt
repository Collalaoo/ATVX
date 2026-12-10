package app.atvx.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class DeviceStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("atvx", Context.MODE_PRIVATE)

    fun loadDevices(): List<SavedDevice> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedDevice(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            host = o.getString("host"),
                            port = o.optInt("port", 5555),
                            lastConnected = o.optLong("lastConnected", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDevices(devices: List<SavedDevice>) {
        val arr = JSONArray()
        devices.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("host", d.host)
                    put("port", d.port)
                    put("lastConnected", d.lastConnected)
                }
            )
        }
        prefs.edit().putString(KEY_DEVICES, arr.toString()).apply()
    }

    fun upsert(device: SavedDevice) {
        val list = loadDevices().toMutableList()
        val idx = list.indexOfFirst {
            it.id == device.id || (it.host == device.host && it.port == device.port)
        }
        if (idx >= 0) list[idx] = device else list.add(device)
        saveDevices(list)
    }

    fun remove(id: String) {
        saveDevices(loadDevices().filterNot { it.id == id })
    }

    fun loadSettings(): AppSettings = AppSettings(
        themeMode = prefs.getString(KEY_THEME, "system") ?: "system",
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true),
        expressiveMotion = prefs.getBoolean(KEY_MOTION, true),
    )

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode)
            .putBoolean(KEY_DYNAMIC, settings.dynamicColor)
            .putBoolean(KEY_MOTION, settings.expressiveMotion)
            .apply()
    }

    companion object {
        private const val KEY_DEVICES = "devices"
        private const val KEY_THEME = "themeMode"
        private const val KEY_DYNAMIC = "dynamicColor"
        private const val KEY_MOTION = "expressiveMotion"

        fun newId(): String = UUID.randomUUID().toString()
    }
}
