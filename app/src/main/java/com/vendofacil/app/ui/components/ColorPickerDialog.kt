package com.vendofacil.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vendofacil.app.R
import com.vendofacil.app.core.Contrast
import com.vendofacil.app.ui.theme.Space

private fun hsvToHex(h: Float, s: Float, v: Float): String {
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
    return "#%06X".format(argb and 0xFFFFFF)
}

private fun hexToHsv(hex: String): FloatArray {
    val hsv = floatArrayOf(0f, 0f, 1f)
    Contrast.parseHex(hex)?.let { android.graphics.Color.colorToHSV(0xFF000000.toInt() or it, hsv) }
    return hsv
}

private fun hsv(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

/** Barra de color con un deslizador encima (el degradado muestra lo que se elige). */
@Composable
private fun GradientSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, colors: List<Color>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(Brush.horizontalGradient(colors)))
            Slider(value = value, onValueChange = onChange, valueRange = range,
                colors = SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
                    thumbColor = MaterialTheme.colorScheme.surfaceContainerLowest, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
        }
    }
}

/**
 * Selector de color manual: tono, saturación y brillo, con la muestra y el código hexadecimal.
 * Avisa si el color no deja leer el texto (en ese caso la app usa su color por defecto).
 */
@Composable
fun ColorPickerDialog(title: String, initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val start = remember { hexToHsv(initial.ifBlank { "#23211F" }) }
    var h by remember { mutableFloatStateOf(start[0]) }
    var s by remember { mutableFloatStateOf(start[1]) }
    var v by remember { mutableFloatStateOf(start[2]) }
    var hexText by remember { mutableStateOf(hsvToHex(h, s, v)) }
    val hex = hsvToHex(h, s, v)
    val (text, readable) = Contrast.bestTextOn(Contrast.parseHex(hex) ?: 0)

    fun setFromHex(raw: String) {
        hexText = raw
        Contrast.normalizeHex(raw)?.let { val n = hexToHsv(it); h = n[0]; s = n[1]; v = n[2] }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(hsv(h, s, v)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text("Aa", color = Color(0xFF000000 or text.toLong()))
                    }
                    OutlinedTextField(hexText, { setFromHex(it.trim().take(7)) }, singleLine = true, label = { Text("#RRGGBB") },
                        modifier = Modifier.padding(start = Space.m))
                }
                GradientSlider(stringResource(R.string.color_hue), h, 0f..360f, (0..6).map { hsv(it * 60f, 1f, 1f) }) { h = it; hexText = hsvToHex(h, s, v) }
                GradientSlider(stringResource(R.string.color_saturation), s, 0f..1f, listOf(hsv(h, 0f, v), hsv(h, 1f, v))) { s = it; hexText = hsvToHex(h, s, v) }
                GradientSlider(stringResource(R.string.color_brightness), v, 0f..1f, listOf(Color.Black, hsv(h, s, 1f))) { v = it; hexText = hsvToHex(h, s, v) }
                if (!readable) Text(stringResource(R.string.business_color_low_contrast), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(hex); onDismiss() }) { Text(stringResource(R.string.action_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
