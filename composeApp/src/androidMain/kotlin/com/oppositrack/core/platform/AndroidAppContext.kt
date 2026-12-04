package com.oppositrack.core.platform

import android.app.Application

/**
 * Contexto de aplicación para los `actual` de Android que no se ejecutan
 * dentro de un composable (widgets y recordatorios).
 *
 * Lo inicializa `OppositrackApplication` antes de componer la app. Es un
 * contenedor deliberadamente pequeño: no expone Context a commonMain.
 */
object AndroidAppContext {

    @Volatile
    var application: Application? = null
        private set

    fun initialize(application: Application) {
        this.application = application
    }
}
