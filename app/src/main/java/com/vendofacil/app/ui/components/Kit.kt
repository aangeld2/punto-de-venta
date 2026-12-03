package com.vendofacil.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vendofacil.app.R
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Emphasis
import com.vendofacil.app.ui.theme.Motion
import com.vendofacil.app.ui.theme.Space
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/*
 * Kit de componentes de Vendo Fácil: tarjetas limpias sobre fondo gris muy claro, un solo color de acción
 * (el principal), verde para lo que va bien y cifras grandes y claras. Todo sale de los roles de M3, así que
 * funciona igual con la marca de cada negocio y en tema oscuro.
 */

/** ¿El esquema actual es oscuro? (la superficie decide, no el sistema: la marca del negocio puede fijar un fondo). */
@Composable
private fun isDarkScheme() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/**
 * Tarjeta base. En claro es blanca sobre el fondo gris; en oscuro, un gris apenas más claro que el fondo.
 * Sin bordes ni sombras: la diferencia de tono basta. Si se puede tocar, se hunde un poco al presionarla.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = if (isDarkScheme()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val touch = if (onClick != null) modifier.pressClick(onClick, onClickLabel, shape = shape) else modifier.clip(shape)
    Column(touch.background(color), content = content)
}

/** Separador fino dentro de una tarjeta. */
@Composable
fun SoftDivider(modifier: Modifier = Modifier, vertical: Boolean = false) {
    val c = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    if (vertical) VerticalDivider(modifier, thickness = 1.dp, color = c) else HorizontalDivider(modifier, thickness = 1.dp, color = c)
}

/** Etiqueta de un dato ("Ventas de hoy"), en el gris de texto secundario. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = Emphasis.label, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/** Dato con su etiqueta: "Puntos" arriba y "140" grande abajo. */
@Composable
fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Label(label)
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = color, maxLines = 1)
    }
}

/**
 * Presión táctil: la pieza se hunde a 0.97 en 140 ms con salida fuerte y vuelve igual de rápido.
 * Con [shape], el ripple respeta las esquinas. Con animaciones desactivadas solo queda el ripple.
 */
fun Modifier.pressClick(onClick: () -> Unit, onClickLabel: String? = null, role: Role = Role.Button, enabled: Boolean = true, shape: Shape? = null): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = Motion.reduced()
    val scale by animateFloatAsState(if (pressed && !reduced) 0.97f else 1f, tween(Motion.PRESS, easing = Motion.EaseOut), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled,
            onClickLabel = onClickLabel, role = role, onClick = onClick)
}

/**
 * Ícono en un círculo tonal del color [tint]. Con [pop] aparece una sola vez (de 0.85× a su tamaño y de
 * transparente a visible en 200 ms, salida fuerte) con una vibración: confirma una visita, una reserva o el
 * inicio de sesión. Con animaciones desactivadas solo aparece con un fundido.
 */
@Composable
fun IconBadge(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    pop: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduced = Motion.reduced()
    val haptics = LocalHapticFeedback.current
    val scale = remember { Animatable(if (pop && !reduced) 0.85f else 1f) }
    val alpha = remember { Animatable(if (pop) 0f else 1f) }
    if (pop) LaunchedEffect(Unit) {
        val spec = tween<Float>(if (reduced) 150 else Motion.POP, easing = Motion.EaseOut)
        launch { scale.animateTo(1f, spec) }
        alpha.animateTo(1f, spec)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    Box(
        modifier.size(size).graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
            .clip(CircleShape).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides tint, content = { content() }) }
}

/**
 * Avance en puntos: [filled] de [total] círculos llenos (visitas usadas, últimas visitas).
 * Se lee en voz alta como "3 de 10".
 */
@Composable
fun ProgressDots(filled: Int, total: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val description = stringResource(R.string.stamps_progress, filled.coerceAtMost(total), total)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    FlowRow(modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i -> Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < filled) color else track)) }
    }
}

/** Bloque de fecha: día grande y mes abreviado. Va a la izquierda de las citas. */
@Composable
fun DateBlock(date: LocalDate, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Column(modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = color)
        Text(date.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())).trimEnd('.').replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Tarjeta con columna de entrada a la izquierda ([lead]: fecha, hora o ícono) sobre un tono suave del principal,
 * y el contenido a la derecha. Es la forma de las citas y las promociones.
 */
@Composable
fun LeadCard(
    lead: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadWidth: Dp = 72.dp,
    onClick: (() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    Panel(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(leadWidth).fillMaxHeight().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)),
                contentAlignment = Alignment.Center) { lead() }
            Column(Modifier.weight(1f).padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs), content = body)
        }
    }
}
