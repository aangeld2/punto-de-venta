package com.vendofacil.app.core

enum class ItemOutcome { DONE, RETRY, FAILED }

/** Reglas del protocolo de sincronización con el servidor (docs/API.md §6). */
object SyncRules {
    /** Cambios por solicitud (RF-SYN-06; el servidor acepta hasta 200). */
    const val PUSH_BATCH = 100
    const val PULL_PAGE = 500

    /** applied/unchanged: se quita de la cola; retry: se conserva; rejected: queda con su error (RF-SYN-12). */
    fun outcome(status: String?): ItemOutcome = when (status) {
        "applied", "unchanged" -> ItemOutcome.DONE
        "retry" -> ItemOutcome.RETRY
        else -> ItemOutcome.FAILED
    }

    /** Retroceso exponencial (RF-SYN-11): 30 s, 1 min, 2 min… hasta 6 h. */
    fun backoffMillis(attempt: Int, baseMillis: Long = 30_000L, maxMillis: Long = 6 * 3_600_000L): Long {
        val n = attempt.coerceIn(0, 20)
        return minOf(maxMillis, baseMillis shl n)
    }
}
