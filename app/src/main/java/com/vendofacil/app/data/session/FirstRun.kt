package com.vendofacil.app.data.session

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Marcas de "primera vez" de esta instalación. Viven fuera de la base de datos para que no se borren al cerrar
 * sesión ni al recuperar datos de la nube: el tutorial se muestra una sola vez por instalación.
 */
class FirstRun(context: Context) {
    private val prefs = context.getSharedPreferences("first_run", Context.MODE_PRIVATE)
    private val _tutorialSeen = MutableStateFlow(prefs.getBoolean(K_TUTORIAL, false))
    val tutorialSeen: StateFlow<Boolean> = _tutorialSeen

    /** Se marca en cuanto el tutorial se abre: aunque se cierre con "atrás" o se mate la app, no vuelve a salir. */
    fun markTutorialSeen() {
        if (_tutorialSeen.value) return
        prefs.edit().putBoolean(K_TUTORIAL, true).apply()
        _tutorialSeen.value = true
    }

    private companion object { const val K_TUTORIAL = "tutorial_seen" }
}
