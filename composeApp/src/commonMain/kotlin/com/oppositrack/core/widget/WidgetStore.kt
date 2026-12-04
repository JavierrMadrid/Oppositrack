package com.oppositrack.core.widget

import com.russhwolf.settings.Settings

/**
 * Contrato mínimo sobre el almacén local.
 *
 * Envolver `Settings` evita filtrar el tipo de la librería en la API pública
 * de [WidgetCache] y [TrainingReminderStore], y permite usar un doble en
 * memoria en los tests sin depender del contexto de Android.
 */
internal interface WidgetKeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)

    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)

    fun getLong(key: String, defaultValue: Long): Long
    fun putLong(key: String, value: Long)

    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
}

/** Almacén real: SharedPreferences en Android y NSUserDefaults en iOS. */
private class SettingsWidgetKeyValueStore(
    private val settings: Settings
) : WidgetKeyValueStore {
    override fun getString(key: String): String? = settings.getStringOrNull(key)
    override fun putString(key: String, value: String) = settings.putString(key, value)
    override fun remove(key: String) = settings.remove(key)

    override fun getInt(key: String, defaultValue: Int): Int =
        settings.getInt(key, defaultValue)

    override fun putInt(key: String, value: Int) = settings.putInt(key, value)

    override fun getLong(key: String, defaultValue: Long): Long =
        settings.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long) = settings.putLong(key, value)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        settings.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) =
        settings.putBoolean(key, value)
}

/**
 * Almacén sin efecto. Se usa cuando la plataforma no puede crear el almacén
 * (por ejemplo, tests JVM sin contexto Android). La caché del widget es
 * información secundaria: un fallo al guardarla nunca debe romper Inicio.
 */
private object NoOpWidgetKeyValueStore : WidgetKeyValueStore {
    override fun getString(key: String): String? = null
    override fun putString(key: String, value: String) = Unit
    override fun remove(key: String) = Unit
    override fun getInt(key: String, defaultValue: Int): Int = defaultValue
    override fun putInt(key: String, value: Int) = Unit
    override fun getLong(key: String, defaultValue: Long): Long = defaultValue
    override fun putLong(key: String, value: Long) = Unit
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = defaultValue
    override fun putBoolean(key: String, value: Boolean) = Unit
}

internal fun platformWidgetStore(): WidgetKeyValueStore = runCatching {
    SettingsWidgetKeyValueStore(Settings())
}.getOrDefault(NoOpWidgetKeyValueStore)
