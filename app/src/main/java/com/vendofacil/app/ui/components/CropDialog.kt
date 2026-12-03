package com.vendofacil.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vendofacil.app.R
import com.vendofacil.app.data.images.CropRect
import com.vendofacil.app.data.images.ImageStore
import org.koin.compose.koinInject
import kotlin.math.max
import kotlin.math.min

/**
 * Encuadre cuadrado (RF-PRO-05): la imagen llena el cuadro y el usuario la mueve y acerca con los dedos.
 * Devuelve el recorte en fracciones de la imagen original orientada.
 */
@Composable
fun CropDialog(source: Uri, onDone: (CropRect) -> Unit, onCancel: () -> Unit) {
    val images: ImageStore = koinInject()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source) { bitmap = runCatching { images.loadPreview(source) }.getOrNull() ?: run { onCancel(); null } }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSide by remember { mutableFloatStateOf(1f) }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.crop_hint), color = Color.White, modifier = Modifier.padding(bottom = 16.dp))
            val bmp = bitmap
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().border(2.dp, Color.White)) {
                if (bmp == null) { CircularProgressIndicator(Modifier.align(Alignment.Center)); return@BoxWithConstraints }
                val box = constraints.maxWidth.toFloat()
                boxSide = box
                // A escala 1 el lado menor de la imagen llena el cuadro.
                val base = box / min(bmp.width, bmp.height)
                fun clamp(o: Offset, s: Float): Offset {
                    val w = bmp.width * base * s; val h = bmp.height * base * s
                    val mx = max(0f, (w - box) / 2); val my = max(0f, (h - box) / 2)
                    return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
                }
                Image(
                    bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = clamp(offset + pan, scale)
                            }
                        }
                        .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                )
                // Guía de tercios
                Canvas(Modifier.fillMaxSize()) {
                    val c = Color.White.copy(alpha = 0.35f)
                    for (i in 1..2) {
                        drawLine(c, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height))
                        drawLine(c, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel), color = Color.White) }
                Button(enabled = bmp != null, onClick = {
                    val b = bmp ?: return@Button
                    // Píxel de imagen bajo el punto de pantalla s: i = W/2 + (s - B/2 - offset) / (base * scale)
                    val box = boxSide
                    val k = (box / min(b.width, b.height)) * scale
                    val left = b.width / 2f + (-box / 2f - offset.x) / k
                    val right = b.width / 2f + (box / 2f - offset.x) / k
                    val top = b.height / 2f + (-box / 2f - offset.y) / k
                    val bottom = b.height / 2f + (box / 2f - offset.y) / k
                    onDone(CropRect(left / b.width, top / b.height, right / b.width, bottom / b.height))
                }) { Text(stringResource(R.string.action_use_photo)) }
            }
        }
    }
}
