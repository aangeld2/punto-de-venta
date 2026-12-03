package com.vendofacil.app.core

sealed interface Field<out T> {
    data class Ok<T>(val value: T) : Field<T>
    data class Error(val reason: Reason) : Field<Nothing>
}

enum class Reason { EMPTY, TOO_LONG, INVALID, ZERO, TOO_HIGH }

/** Reglas de captura de productos y servicios (RF-PRO-07/08/09, RF-NEG-11, RN-09). */
object ProductRules {
    const val NAME_MAX = 40
    const val DESCRIPTION_MAX = 140
    const val MAX_ACTIVE = 100

    private fun length(s: String) = s.codePointCount(0, s.length)

    fun name(raw: String): Field<String> {
        val t = raw.trim()
        return when {
            t.isEmpty() -> Field.Error(Reason.EMPTY)
            length(t) > NAME_MAX -> Field.Error(Reason.TOO_LONG)
            else -> Field.Ok(t)
        }
    }

    fun price(raw: String): Field<Long> {
        if (raw.isBlank()) return Field.Error(Reason.EMPTY)
        val cents = Money.parse(raw) ?: return Field.Error(Reason.INVALID)
        return when {
            cents <= 0 -> Field.Error(Reason.ZERO)
            cents > Money.MAX_CENTS -> Field.Error(Reason.TOO_HIGH)
            else -> Field.Ok(cents)
        }
    }

    /** Costo opcional: vacío = sin costo; cero es válido. */
    fun cost(raw: String): Field<Long?> {
        if (raw.isBlank()) return Field.Ok(null)
        val cents = Money.parse(raw) ?: return Field.Error(Reason.INVALID)
        return if (cents > Money.MAX_CENTS) Field.Error(Reason.TOO_HIGH) else Field.Ok(cents)
    }

    fun description(raw: String): Field<String?> {
        val t = raw.trim()
        return when {
            t.isEmpty() -> Field.Ok(null)
            length(t) > DESCRIPTION_MAX -> Field.Error(Reason.TOO_LONG)
            else -> Field.Ok(t)
        }
    }
}
