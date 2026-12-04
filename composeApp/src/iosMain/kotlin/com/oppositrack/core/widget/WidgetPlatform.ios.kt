package com.oppositrack.core.widget

/**
 * P-20 · iOS bloqueado.
 *
 * Un widget de inicio necesita un target de extensión WidgetKit y los
 * recordatorios requieren UNUserNotificationCenter con permisos y categorías.
 * Ambos exigen Xcode en macOS; no hay target ni proyecto de widgets en
 * `iosApp`. La caché sí se guarda en NSUserDefaults, lista para cuando se
 * cree la extensión, pero no hay ningún consumidor nativo todavía.
 */
actual fun refreshHomeWidget() = Unit

actual fun syncReminderSchedule() = Unit
