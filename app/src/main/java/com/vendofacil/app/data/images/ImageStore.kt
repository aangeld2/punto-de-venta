package com.vendofacil.app.data.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Recorte cuadrado elegido por el usuario, en fracciones (0..1) del ancho y alto de la imagen ya orientada. */
data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Imágenes en el almacenamiento interno (RF-LOC-04).
 * Fotos de productos: recorte cuadrado (el que elija el usuario o el centro), máximo 800 px, JPEG ~200 KB (RF-PRO-05/06).
 * Logotipo: PNG cuadrado de 512 px, menos de 512 KB (RF-NEG-03).
 */
class ImageStore(private val context: Context) {
    private val dir get() = File(context.filesDir, "photos").apply { mkdirs() }

    /** Imagen orientada y reducida para mostrarla en el editor de encuadre. */
    suspend fun loadPreview(source: Uri, maxSide: Int = 1280): Bitmap = withContext(Dispatchers.IO) { decodeOriented(source, maxSide) }

    suspend fun saveProductPhoto(source: Uri, productId: String, version: Int, crop: CropRect? = null): String = withContext(Dispatchers.IO) {
        val square = cropSquare(decodeOriented(source, DECODE_SIDE), crop, MAX_SIDE)
        val bytes = compressJpeg(square)
        square.recycle()
        write("${productId}_v$version.jpg", bytes)
    }

    suspend fun saveLogo(source: Uri, version: Int, crop: CropRect? = null): String = withContext(Dispatchers.IO) {
        var side = LOGO_SIDE
        val square = cropSquare(decodeOriented(source, DECODE_SIDE), crop, LOGO_SIDE)
        var bytes = png(square)
        while (bytes.size > LOGO_MAX_BYTES && side > 128) {   // PNG no tiene "calidad": se reduce el tamaño
            side = (side * 0.75f).roundToInt()
            bytes = png(Bitmap.createScaledBitmap(square, side, side, true))
        }
        square.recycle()
        write("logo_v$version.png", bytes)
    }

    suspend fun saveDownloaded(bytes: ByteArray, productId: String, version: Int): String = withContext(Dispatchers.IO) {
        write("${productId}_v$version.jpg", bytes)
    }

    suspend fun saveLogoBytes(bytes: ByteArray, version: Int): String = withContext(Dispatchers.IO) { write("logo_v$version.png", bytes) }

    fun read(path: String): ByteArray = File(path).readBytes()

    fun delete(path: String?) {
        if (path != null) runCatching { File(path).delete() }
    }

    fun clearAll() {
        runCatching { dir.deleteRecursively() }
        runCatching { File(context.cacheDir, "camera").deleteRecursively() }
        runCatching { File(context.cacheDir, "exports").deleteRecursively() }
    }

    /** Archivo temporal para que la cámara del sistema guarde la foto (se comparte con un FileProvider). */
    fun newCameraFile(): File = File(File(context.cacheDir, "camera").apply { mkdirs() }, "captura_${System.currentTimeMillis()}.jpg")

    private fun write(name: String, bytes: ByteArray): String {
        val f = File(dir, name)
        f.writeBytes(bytes)
        return f.absolutePath
    }

    /** Decodifica reduciendo (el lado menor queda >= maxSide si la imagen lo permite) y aplica la rotación EXIF. */
    private fun decodeOriented(source: Uri, maxSide: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val raw = resolver.openInputStream(source)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("No se pudo leer la imagen")
        val rotation = runCatching { resolver.openInputStream(source)!!.use { ExifInterface(it).rotationDegrees } }.getOrDefault(0)
        if (rotation == 0) return raw
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    /** Recorta un cuadrado (el elegido o el centro) y lo reduce a [targetSide] como máximo. */
    private fun cropSquare(src: Bitmap, crop: CropRect?, targetSide: Int): Bitmap {
        val w = src.width; val h = src.height
        var side: Int; var x: Int; var y: Int
        if (crop == null) {
            side = min(w, h); x = (w - side) / 2; y = (h - side) / 2
        } else {
            x = (crop.left.coerceIn(0f, 1f) * w).roundToInt()
            y = (crop.top.coerceIn(0f, 1f) * h).roundToInt()
            side = min(((crop.right - crop.left) * w).roundToInt(), ((crop.bottom - crop.top) * h).roundToInt())
            side = side.coerceIn(1, min(w, h))
            x = x.coerceIn(0, w - side); y = y.coerceIn(0, h - side)
        }
        val scale = min(1f, targetSide.toFloat() / side)
        val m = Matrix().apply { postScale(scale, scale) }
        val out = Bitmap.createBitmap(src, x, y, side, side, m, true)
        if (out !== src) src.recycle()
        return out
    }

    private fun compressJpeg(b: Bitmap): ByteArray {
        var quality = 85
        while (true) {
            val out = ByteArrayOutputStream()
            b.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() <= TARGET_BYTES || quality <= 55) return out.toByteArray()
            quality = max(55, quality - 10)
        }
    }

    private fun png(b: Bitmap): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    companion object {
        const val MAX_SIDE = 800
        const val DECODE_SIDE = 1600
        const val TARGET_BYTES = 200 * 1024
        const val LOGO_SIDE = 512
        const val LOGO_MAX_BYTES = 512 * 1024
    }
}
