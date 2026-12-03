package com.vendofacil.app.core

/** CSV compatible con Excel en español (RF-CTA-07): UTF-8 con BOM, separador coma, CRLF. */
object Csv {
    const val BOM = "\uFEFF"

    fun escape(v: String?): String {
        if (v == null) return ""
        // Evita que Excel interprete fórmulas en celdas que empiezan con =, +, -, @
        val safe = if (v.isNotEmpty() && v[0] in "=+-@") "'$v" else v
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun row(vararg fields: String?): String = fields.joinToString(",") { escape(it) } + "\r\n"

    /** Centavos a "25.50" (sin símbolo, para que Excel lo trate como número). */
    fun amount(cents: Long?): String = cents?.let { Money.toInput(it).let { s -> if (s.contains('.')) s else "$s.00" } } ?: ""
}
