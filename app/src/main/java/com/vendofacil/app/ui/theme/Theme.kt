package com.vendofacil.app.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.vendofacil.app.R
import com.vendofacil.app.core.Contrast
import com.vendofacil.app.core.SchemeBuilder
import com.vendofacil.app.core.SchemeColors

/** Colores de la marca del negocio; null = la paleta de la app (rosa). */
data class Brand(val primary: String? = null, val secondary: String? = null, val accent: String? = null, val background: String? = null)

/** Roles propios que M3 no trae: aviso (pocas existencias, membresía por vencer). Armonizados con la marca. */
@Immutable
data class ExtendedColors(val warning: Color, val warningContainer: Color, val onWarningContainer: Color)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(Color(0xFF8A5A00), Color(0xFFFFDDB8), Color(0xFF2C1700))
}

/**
 * Tipografía "impresa": Roboto del sistema en la escala M3, con cifras tabulares en todos los estilos (los montos y horas
 * no bailan al cambiar) y títulos un punto más firmes. Etiquetas y cifras destacadas: [Emphasis].
 */
private val base = Typography()
private fun TextStyle.tnum() = copy(fontFeatureSettings = "tnum")
val AppTypography = Typography(
    displayLarge = base.displayLarge.tnum().copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = base.displayMedium.tnum().copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    displaySmall = base.displaySmall.tnum().copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.tnum(),
    bodyLarge = base.bodyLarge.tnum(), bodyMedium = base.bodyMedium.tnum(), bodySmall = base.bodySmall.tnum(),
    labelLarge = base.labelLarge.tnum(), labelMedium = base.labelMedium.tnum(), labelSmall = base.labelSmall.tnum(),
)

/** Etiqueta de un dato y cifra protagonista. */
object Emphasis {
    /** Etiqueta pequeña de un dato ("Ventas de hoy"), en minúsculas normales. */
    val label @Composable get() = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal)
    /** Cifra protagonista ("$2,480"). */
    val figure @Composable get() = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.75).sp)
}

/** Esquinas de 8, 12, 16, 24 y 28 dp: tarjetas suaves; botones y chips conservan la forma completa de M3. */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Sistema de espaciado de 8 dp (M3): márgenes, rellenos y separaciones salen de aquí. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Margen lateral de las pantallas en ventanas compactas. */
    val screen = 16.dp
}

/**
 * Movimiento. Curvas fuertes (las de fábrica se sienten tibias): salida rápida para lo que entra o responde,
 * entrada-salida para lo que se mueve en pantalla. Nada de UI pasa de 300 ms salvo hojas y diálogos.
 * Lo que se usa decenas de veces al día (cambiar de pestaña, vender) no lleva coreografía.
 */
object Motion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val Drawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    const val PRESS = 140
    const val SMALL = 180
    const val ENTER = 240
    const val EXIT = 180
    const val POP = 200

    /** El usuario quitó las animaciones del sistema (Opciones de desarrollador o Accesibilidad). */
    @Composable
    fun reduced(): Boolean {
        val context = LocalContext.current
        return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    }
}

private fun c(rgb: Int) = Color(0xFF000000 or rgb.toLong())

private fun SchemeColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(primary), onPrimary = c(onPrimary), primaryContainer = c(primaryContainer),
        onPrimaryContainer = c(onPrimaryContainer), inversePrimary = c(inversePrimary), surfaceTint = c(primary),
        secondary = c(secondary), onSecondary = c(onSecondary), secondaryContainer = c(secondaryContainer), onSecondaryContainer = c(onSecondaryContainer),
        tertiary = c(tertiary), onTertiary = c(onTertiary), tertiaryContainer = c(tertiaryContainer), onTertiaryContainer = c(onTertiaryContainer),
        error = c(error), onError = c(onError), errorContainer = c(errorContainer), onErrorContainer = c(onErrorContainer),
        background = c(surface), onBackground = c(onSurface), surface = c(surface), onSurface = c(onSurface),
        surfaceVariant = c(surfaceVariant), onSurfaceVariant = c(onSurfaceVariant),
        inverseSurface = c(inverseSurface), inverseOnSurface = c(inverseOnSurface),
        outline = c(outline), outlineVariant = c(outlineVariant), scrim = Color.Black,
        surfaceBright = c(surfaceBright), surfaceDim = c(surfaceDim),
        surfaceContainerLowest = c(surfaceContainerLowest), surfaceContainerLow = c(surfaceContainerLow),
        surfaceContainer = c(surfaceContainer), surfaceContainerHigh = c(surfaceContainerHigh),
        surfaceContainerHighest = c(surfaceContainerHighest),
    )
}

/**
 * Tema de la app: el esquema COMPLETO de Material 3 sale de paletas tonales generadas desde las semillas de
 * res/values/colors.xml ("Rosa": rosa clásico, gris rosado, verde y grises claros) o desde la marca del negocio. Claro u oscuro según el
 * sistema, salvo que el negocio elija un fondo: entonces el fondo decide.
 */
@Composable
fun VendoTheme(brand: Brand = Brand(), applySystemBars: Boolean = true, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val defaultPrimary = colorResource(R.color.seed_primary).toArgb() and 0xFFFFFF
    val defaultSecondary = colorResource(R.color.seed_secondary).toArgb() and 0xFFFFFF
    val defaultAccent = colorResource(R.color.seed_accent).toArgb() and 0xFFFFFF
    val paper = colorResource(R.color.seed_paper).toArgb() and 0xFFFFFF
    val scheme = remember(brand, systemDark, defaultPrimary, defaultSecondary, defaultAccent, paper) {
        fun parse(h: String?) = h?.let { Contrast.parseHex(it) }
        val custom = brand.primary != null
        SchemeBuilder.build(
            primarySeed = parse(brand.primary) ?: defaultPrimary,
            secondarySeed = parse(brand.secondary) ?: defaultSecondary,
            // El acento de la app solo acompaña a la paleta de la app; con marca propia, M3 deriva uno.
            tertiarySeed = parse(brand.accent) ?: if (custom) null else defaultAccent,
            backgroundSeed = parse(brand.background),
            systemDark = systemDark,
            // Grises neutros solo con la paleta de la app; una marca propia tiñe sus grises con su color.
            neutralSeed = if (custom) null else paper,
        )
    }
    val colorScheme = remember(scheme) { scheme.toColorScheme() }
    val extended = remember(scheme) { ExtendedColors(c(scheme.warning), c(scheme.warningContainer), c(scheme.onWarningContainer)) }

    // Íconos de las barras del sistema claros u oscuros según el fondo real (que puede no seguir al sistema).
    val view = LocalView.current
    if (applySystemBars && !LocalInspectionMode.current) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !scheme.isDark
                isAppearanceLightNavigationBars = !scheme.isDark
            }
        }
    }

    MaterialTheme(colorScheme = colorScheme, typography = AppTypography, shapes = AppShapes) {
        CompositionLocalProvider(LocalExtendedColors provides extended, content = content)
    }
}
