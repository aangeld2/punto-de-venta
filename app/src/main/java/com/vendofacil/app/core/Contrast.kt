package com.vendofacil.app.core

import kotlin.math.pow

/** Contraste WCAG 2.x para validar la paleta del negocio (RF-NEG-07, RNF-USA-05). */
object Contrast {
    const val MIN_TEXT = 4.5

    /** "#B3261E" -> 0xB3261E; null si no es #RRGGBB. */
    fun parseHex(hex: String): Int? {
        val m = Regex("^#?([0-9A-Fa-f]{6})$").matchEntire(hex.trim()) ?: return null
        return m.groupValues[1].toInt(16)
    }

    fun normalizeHex(hex: String): String? = parseHex(hex)?.let { "#%06X".format(it) }

    private fun channel(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    fun luminance(rgb: Int): Double =
        0.2126 * channel(rgb shr 16 and 0xFF) + 0.7152 * channel(rgb shr 8 and 0xFF) + 0.0722 * channel(rgb and 0xFF)

    fun ratio(a: Int, b: Int): Double {
        val la = luminance(a); val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /** Texto (blanco o negro) con mejor contraste sobre el color dado, y si cumple el mínimo. */
    fun bestTextOn(background: Int): Pair<Int, Boolean> {
        val white = 0xFFFFFF; val black = 0x000000
        val best = if (ratio(background, white) >= ratio(background, black)) white else black
        return best to (ratio(background, best) >= MIN_TEXT)
    }
}
