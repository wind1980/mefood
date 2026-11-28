package it.edoardo.mefood.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

object Photos {
    /** File temporaneo per la fotocamera e il suo Uri condivisibile. */
    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "scatto_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun photosDir(context: Context): File = File(context.filesDir, "photos").apply { mkdirs() }

    /**
     * Copia la foto (fotocamera o galleria) nella memoria dell'app, raddrizzata e ridotta a 1280 px:
     * abbastanza per riconoscere il piatto, leggera per lo storico di anni.
     */
    suspend fun importPhoto(context: Context, source: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) sample *= 2
        val bitmap = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Foto non leggibile")
        val rotation = resolver.openInputStream(source)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val upright = if (rotation != 0f) {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotation) }, true)
        } else bitmap
        val scaled = scaleTo(upright, 1280)
        val out = File(photosDir(context), "pasto_${System.currentTimeMillis()}.jpg")
        out.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        out.absolutePath
    }

    /** Versione più piccola da mandare all'AI (meno token, stessa qualità di riconoscimento). */
    suspend fun jpegForAi(path: String): ByteArray = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeFile(path) ?: throw IllegalStateException("Foto non trovata")
        val small = scaleTo(bitmap, 1024)
        ByteArrayOutputStream().use {
            small.compress(Bitmap.CompressFormat.JPEG, 80, it)
            it.toByteArray()
        }
    }

    private fun scaleTo(b: Bitmap, maxSide: Int): Bitmap {
        val longSide = max(b.width, b.height)
        if (longSide <= maxSide) return b
        val ratio = maxSide.toFloat() / longSide
        return Bitmap.createScaledBitmap(b, (b.width * ratio).toInt(), (b.height * ratio).toInt(), true)
    }
}
