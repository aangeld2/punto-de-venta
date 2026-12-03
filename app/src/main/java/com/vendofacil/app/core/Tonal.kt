package com.vendofacil.app.core

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Paletas tonales de Material 3 a partir de un color semilla, sin dependencias.
 *
 * Material usa HCT (tono = L* de CIELAB). Aquí se usa CIE LCh: el **tono** es exactamente el mismo L* que HCT
 * (0 = negro, 100 = blanco), y el matiz y la croma se toman del color semilla. Si un tono no cabe en sRGB con esa
 * croma, se reduce la croma hasta que quepa (igual que hace HCT). El resultado son las paletas 0..100 que M3 usa
 * para construir los roles de color (primary = tono 40 en claro, 80 en oscuro, etc.).
 */
object Tonal {
    /** Color en el espacio LCh (L* 0..100, croma, matiz en grados). */
    data class Lch(val l: Double, val c: Double, val h: Double)

    // ----------------------------------------------------------------- sRGB <-> Lab (D65)
    private fun lin(c: Int): Double { val s = c / 255.0; return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
    private fun gam(v: Double): Double = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
    private const val XN = 0.95047; private const val YN = 1.0; private const val ZN = 1.08883
    private fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
    private fun fInv(t: Double) = if (t * t * t > 216.0 / 24389) t * t * t else (116 * t - 16) / (24389.0 / 27)

    fun toLch(rgb: Int): Lch {
        val r = lin(rgb shr 16 and 0xFF); val g = lin(rgb shr 8 and 0xFF); val b = lin(rgb and 0xFF)
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / XN
        val y = (0.2126729 * r + 0.7151522 * g + 0.0721750 * b) / YN
        val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / ZN
        val l = 116 * f(y) - 16; val a = 500 * (f(x) - f(y)); val bb = 200 * (f(y) - f(z))
        val h = Math.toDegrees(atan2(bb, a)).let { if (it < 0) it + 360 else it }
        return Lch(l, hypot(a, bb), h)
    }

    /** null si el color cae fuera de sRGB. */
    private fun fromLchOrNull(l: Double, c: Double, h: Double): Int? {
        val a = c * cos(Math.toRadians(h)); val b = c * sin(Math.toRadians(h))
        val fy = (l + 16) / 116; val fx = fy + a / 500; val fz = fy - b / 200
        val x = fInv(fx) * XN; val y = (if (l > 8) fy * fy * fy else l / (24389.0 / 27)) * YN; val z = fInv(fz) * ZN
        val r = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z
        val g = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z
        val bl = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z
        val eps = 1e-4
        if (r < -eps || r > 1 + eps || g < -eps || g > 1 + eps || bl < -eps || bl > 1 + eps) return null
        fun ch(v: Double) = (gam(v.coerceIn(0.0, 1.0)) * 255).roundToInt().coerceIn(0, 255)
        return (ch(r) shl 16) or (ch(g) shl 8) or ch(bl)
    }

    /** Color con ese tono (L*) y matiz; la croma se reduce lo necesario para quedar dentro de sRGB. */
    fun tone(h0: Double, c: Double, tone: Double): Int {
        val t = tone.coerceIn(0.0, 100.0)
        // En LCh los azules claros se van a lila (efecto Abney): se corrige el matiz hacia el azul en tonos altos.
        val h = if (h0 in 250.0..310.0 && t > 60) h0 - (t - 60) / 40 * 14 else h0
        if (t <= 0.0) return 0x000000
        if (t >= 100.0) return 0xFFFFFF
        fromLchOrNull(t, c, h)?.let { return it }
        var lo = 0.0; var hi = c
        repeat(24) { val mid = (lo + hi) / 2; if (fromLchOrNull(t, mid, h) != null) lo = mid else hi = mid }
        return fromLchOrNull(t, lo, h) ?: fromLchOrNull(t, 0.0, h)!!
    }

    /** Paleta tonal: misma tinta y croma, cualquier tono 0..100. */
    class Palette(val hue: Double, val chroma: Double) {
        operator fun get(t: Int): Int = tone(hue, chroma, t.toDouble())
        companion object {
            fun of(seed: Int, chroma: Double? = null): Palette { val l = toLch(seed); return Palette(l.h, chroma ?: l.c) }
        }
    }

    fun luminanceTone(rgb: Int): Double = toLch(rgb).l
}

/** Todos los roles de color de Material 3, como enteros 0xRRGGBB. Se convierten a `ColorScheme` en la capa de UI. */
data class SchemeColors(
    val primary: Int, val onPrimary: Int, val primaryContainer: Int, val onPrimaryContainer: Int, val inversePrimary: Int,
    val secondary: Int, val onSecondary: Int, val secondaryContainer: Int, val onSecondaryContainer: Int,
    val tertiary: Int, val onTertiary: Int, val tertiaryContainer: Int, val onTertiaryContainer: Int,
    val error: Int, val onError: Int, val errorContainer: Int, val onErrorContainer: Int,
    val surface: Int, val onSurface: Int, val surfaceVariant: Int, val onSurfaceVariant: Int,
    val surfaceDim: Int, val surfaceBright: Int,
    val surfaceContainerLowest: Int, val surfaceContainerLow: Int, val surfaceContainer: Int,
    val surfaceContainerHigh: Int, val surfaceContainerHighest: Int,
    val inverseSurface: Int, val inverseOnSurface: Int,
    val outline: Int, val outlineVariant: Int,
    /** Color "aviso" propio de la app (pocas existencias), armonizado con la marca. */
    val warning: Int, val onWarningContainer: Int, val warningContainer: Int,
    val isDark: Boolean,
)

/**
 * Esquema completo de Material 3 a partir de las semillas de la marca:
 * - **primary**: color principal; **secondary**: botón Vendido y acentos cálidos; **tertiary**: acento; **background**: fondo.
 * - Sin fondo propio, las superficies usan exactamente los tonos de M3 (claro: 98/96/94/92/90, oscuro: 6/10/12/17/22).
 * - Con fondo propio, el fondo decide si el esquema es claro u oscuro y las superficies se escalonan desde él.
 * - Los colores elegidos se respetan tal cual en el tema claro (fidelidad a la marca) si su texto se lee bien.
 */
object SchemeBuilder {
    private const val ERROR_SEED = 0xB3261E
    private const val WARNING_SEED = 0xB06000

    /**
     * Fondo legible: un fondo de tono medio no deja leer ningún texto, así que se acerca al extremo más cercano
     * (tono 94 o más si es claro, 12 o menos si es oscuro) conservando su tinte. Si ya es legible, se usa tal cual.
     */
    fun readableBackground(seed: Int): Int {
        val l = Tonal.toLch(seed)
        return when {
            l.l >= 94 || l.l <= 12 -> seed
            l.l >= 50 -> Tonal.tone(l.h, l.c, 94.0)
            else -> Tonal.tone(l.h, l.c, 12.0)
        }
    }

    fun build(
        primarySeed: Int,
        secondarySeed: Int,
        tertiarySeed: Int? = null,
        backgroundSeed: Int? = null,
        systemDark: Boolean,
        neutralSeed: Int? = null,
    ): SchemeColors {
        val bg = backgroundSeed?.let { readableBackground(it) }
        val dark = bg?.let { Tonal.luminanceTone(it) < 50 } ?: systemDark
        val p = Tonal.Palette.of(primarySeed)
        val s = Tonal.Palette.of(secondarySeed)
        // Sin acento elegido: el de M3 (matiz +60°, croma media).
        val t = tertiarySeed?.let { Tonal.Palette.of(it) } ?: Tonal.Palette((p.hue + 60) % 360, 24.0)
        val e = Tonal.Palette.of(ERROR_SEED)
        val w = Tonal.Palette.of(WARNING_SEED)
        // Neutros con un toque del color de fondo o del principal (croma 6 y 8 como máximo, como M3). Un principal
        // casi gris (grafito) da grises casi puros: no se tiñe el fondo de un color que la marca no tiene.
        // Con un principal sin color, el matiz de los grises sale del secundario (piedra cálida), con croma mínima.
        val pLch = Tonal.toLch(primarySeed)
        // La paleta propia de la app trae un "papel" (neutralSeed): los grises toman su matiz cálido en vez del principal.
        val nLch = Tonal.toLch(bg ?: neutralSeed ?: if (pLch.c < 12) secondarySeed else primarySeed)
        // Grises casi neutros con un leve tinte de la marca: con croma 6 (M3 estándar) un rosa vuelve morados los
        // fondos oscuros. En oscuro, más neutros todavía.
        val n = Tonal.Palette(nLch.h, if (bg != null) minOf(nLch.c, 16.0) else minOf(nLch.c, if (dark) 2.0 else 3.0))
        val nv = Tonal.Palette(nLch.h, if (bg != null) minOf(nLch.c + 4, 20.0) else minOf(nLch.c + 2, if (dark) 4.0 else 6.0))

        // Tonos de superficie: los de M3 o, con fondo propio, escalonados a partir de él.
        data class Tones(val surface: Double, val dim: Double, val bright: Double, val lowest: Double,
                         val low: Double, val mid: Double, val high: Double, val highest: Double)
        val std = if (dark) Tones(6.0, 6.0, 24.0, 4.0, 10.0, 12.0, 17.0, 22.0)
                  else Tones(98.0, 87.0, 98.0, 100.0, 96.0, 94.0, 92.0, 90.0)
        val tones = bg?.let {
            val base = Tonal.luminanceTone(it)
            val k = base - std.surface
            Tones(base, std.dim + k, std.bright + k, std.lowest + k, std.low + k, std.mid + k, std.high + k, std.highest + k)
        } ?: std
        fun nt(tone: Double) = n[tone.roundToInt().coerceIn(0, 100)]
        val surface = bg ?: nt(tones.surface)

        /** Color de marca exacto si es legible como relleno; si no, el tono estándar de su paleta. */
        fun fidel(seed: Int, palette: Tonal.Palette, std: Int): Int =
            if (!dark && Contrast.bestTextOn(seed).second) seed else palette[std]

        // En oscuro el principal va en tono 70 (no 80): con 80 un rosa se vuelve pastel de caramelo.
        val primary = fidel(primarySeed, p, if (dark) 70 else 40)
        val secondary = fidel(secondarySeed, s, if (dark) 80 else 40)
        val tertiary = tertiarySeed?.let { fidel(it, t, if (dark) 80 else 40) } ?: t[if (dark) 80 else 40]

        /** Texto sobre un relleno: el tono 10/20 o 100 de su paleta; si no llega a 4.5:1, negro o blanco puros. */
        fun on(fill: Int, pal: Tonal.Palette): Int {
            val best = listOf(pal[if (dark) 20 else 10], pal[100]).maxBy { Contrast.ratio(fill, it) }
            if (Contrast.ratio(fill, best) >= Contrast.MIN_TEXT) return best
            return listOf(0x000000, 0xFFFFFF).maxBy { Contrast.ratio(fill, it) }
        }

        // Contenedores con croma contenida: un rojo o naranja a croma plena en tono 30 se ve chillón, sobre todo en oscuro.
        fun soft(pal: Tonal.Palette, max: Double) = Tonal.Palette(pal.hue, minOf(pal.chroma, max))
        // El principal conserva más color en su contenedor; secundario y terciario quedan quietos (como M3, croma ~16-20).
        val pc = soft(p, if (dark) 28.0 else 30.0)
        val sc = soft(s, if (dark) 18.0 else 20.0)
        val tc = soft(t, if (dark) 20.0 else 24.0)
        return SchemeColors(
            primary = primary, onPrimary = on(primary, p),
            primaryContainer = pc[if (dark) 30 else 90], onPrimaryContainer = pc[if (dark) 90 else 10],
            inversePrimary = p[if (dark) 40 else 80],
            secondary = secondary, onSecondary = on(secondary, s),
            secondaryContainer = sc[if (dark) 30 else 90], onSecondaryContainer = sc[if (dark) 90 else 10],
            tertiary = tertiary, onTertiary = on(tertiary, t),
            tertiaryContainer = tc[if (dark) 30 else 90], onTertiaryContainer = tc[if (dark) 90 else 10],
            error = e[if (dark) 80 else 40], onError = e[if (dark) 20 else 100],
            errorContainer = e[if (dark) 30 else 90], onErrorContainer = e[if (dark) 90 else 10],
            surface = surface, onSurface = n[if (dark) 90 else 10],
            surfaceVariant = nt(tones.highest), onSurfaceVariant = nv[if (dark) 80 else 30],
            surfaceDim = nt(tones.dim), surfaceBright = nt(tones.bright),
            surfaceContainerLowest = nt(tones.lowest),
            surfaceContainerLow = nt(tones.low),
            surfaceContainer = nt(tones.mid),
            surfaceContainerHigh = nt(tones.high),
            surfaceContainerHighest = nt(tones.highest),
            inverseSurface = n[if (dark) 90 else 20], inverseOnSurface = n[if (dark) 20 else 95],
            outline = nv[if (dark) 60 else 50], outlineVariant = nv[if (dark) 30 else 80],
            warning = w[if (dark) 80 else 40], warningContainer = w[if (dark) 30 else 90], onWarningContainer = w[if (dark) 90 else 10],
            isDark = dark,
        )
    }
}
