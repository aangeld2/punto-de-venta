package com.vendofacil.app.core

/** Última respuesta verificada de get_access_status / verify-purchase, guardada en el teléfono. */
data class AccessSnapshot(
    val state: String,
    val isEntitled: Boolean,
    val entitledUntilMillis: Long?,
    val verifiedAtMillis: Long?,
    val offlineGraceDays: Int,
)

enum class AccessLevel { FULL, READ_ONLY }

/**
 * Regla de uso sin conexión (RF-SUS-11, RN-17): acceso completo mientras la suscripción esté vigente
 * y la última verificación no tenga más de offline_grace_days. Si no, modo de solo lectura (RF-SUS-13/14).
 */
object AccessPolicy {
    private const val DAY = 86_400_000L

    fun level(s: AccessSnapshot?, nowMillis: Long): AccessLevel {
        if (s == null || !s.isEntitled) return AccessLevel.READ_ONLY
        val until = s.entitledUntilMillis ?: return AccessLevel.READ_ONLY
        val verified = s.verifiedAtMillis ?: return AccessLevel.READ_ONLY
        val graceEnd = verified + s.offlineGraceDays.coerceAtLeast(0) * DAY
        return if (nowMillis < until && nowMillis < graceEnd) AccessLevel.FULL else AccessLevel.READ_ONLY
    }

    /** Estados en los que conviene avisar del método de pago (RF-SUS-12). */
    fun needsPaymentFix(state: String?) = state == "in_grace" || state == "on_hold"
}
