package com.vendofacil.app.core

import kotlin.math.abs

/** Dinero siempre en centavos enteros (RF-LOC-07). */
object Money {
    /** 99,999.99 MXN (RF-PRO-08). */
    const val MAX_CENTS = 9_999_999L

    /** 1234550 -> "$12,345.50"; -500 -> "-$5.00". */
    fun format(cents: Long): String {
        val sign = if (cents < 0) "-$" else "$"
        val a = abs(cents)
        val pesos = (a / 100).toString().reversed().chunked(3).joinToString(",").reversed()
        return sign + pesos + "." + (a % 100).toString().padStart(2, '0')
    }

    /** Para prellenar campos de edición: 2550 -> "25.50"; 2500 -> "25". */
    fun toInput(cents: Long?): String {
        if (cents == null) return ""
        return if (cents % 100 == 0L) (cents / 100).toString()
        else "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
    }

    /**
     * Interpreta lo que escribe el usuario: "25", "25.5", "$1,234.50", "25,50" (teclados con coma decimal).
     * Devuelve centavos, o null si el texto no es un monto válido.
     */
    fun parse(input: String): Long? {
        var s = input.trim().removePrefix("$").trim().replace(" ", "")
        if (s.isEmpty()) return null
        val commas = s.count { it == ',' }
        s = if (!s.contains('.') && commas == 1 && Regex(",\\d{1,2}$").containsMatchIn(s)) s.replace(',', '.')
        else s.replace(",", "")
        val m = Regex("""^(\d{1,7})(?:\.(\d{0,2}))?$""").matchEntire(s) ?: return null
        val pesos = m.groupValues[1].toLong()
        val frac = m.groupValues[2].padEnd(2, '0')
        return pesos * 100 + frac.toLong()
    }
}
