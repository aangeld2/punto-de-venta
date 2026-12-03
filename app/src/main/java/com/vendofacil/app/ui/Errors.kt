package com.vendofacil.app.ui

import com.vendofacil.app.data.remote.ApiException
import com.vendofacil.app.data.remote.NetworkException

/** Código corto del error (el que el servidor envía en la excepción, o "network"). Las pantallas lo traducen. */
fun Throwable.code(): String = when (this) {
    is NetworkException -> "network"
    is ApiException -> code ?: "generic"
    else -> "generic"
}
