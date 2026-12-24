package com.brailleokuyucu.app.settings

import android.content.Context
import androidx.core.content.edit

/** Metnin nereden geldiği. */
enum class Source { DEVICE, SERVER, DEMO }

data class AppSettings(
    val source: Source = Source.DEVICE,
    val serverAddress: String = "",
    val speechRate: Float = 1f,
    val readAutomatically: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load() = AppSettings(
        source = Source.entries.find { it.name == prefs.getString("source", null) } ?: Source.DEVICE,
        serverAddress = prefs.getString("serverAddress", "").orEmpty(),
        speechRate = prefs.getFloat("speechRate", 1f),
        readAutomatically = prefs.getBoolean("readAutomatically", true),
    )

    fun save(settings: AppSettings) = prefs.edit {
        putString("source", settings.source.name)
        putString("serverAddress", settings.serverAddress)
        putFloat("speechRate", settings.speechRate)
        putBoolean("readAutomatically", settings.readAutomatically)
    }
}
