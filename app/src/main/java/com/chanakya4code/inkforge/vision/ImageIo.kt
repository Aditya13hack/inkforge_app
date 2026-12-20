package com.chanakya4code.inkforge.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.camera.core.ImageProxy
import com.chanakya4code.inkforge.core.InkLog
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Memory-safe bitmap decoding, rotation, downscaling, and CameraX ImageProxy conversion (Part C7 / G1).
 */
object ImageIo {
    private const val MAX_GALLERY_LONG_SIDE = 2048

    /** Converts a CameraX [ImageProxy] to a software ARGB_8888 landscape [Bitmap]. */
    fun fromImageProxy(image: ImageProxy): Bitmap {
        val raw = image.toBitmap()
        val rotated = rotate(raw, image.imageInfo.rotationDegrees.toFloat())
        if (rotated !== raw) raw.recycle()
        return ensureLandscape(rotated)
    }

    /** Decodes a Photo Picker URI at <= 2048 px long side using software allocation (safe for getPixels). */
    fun decodeGalleryUri(context: Context, uri: Uri, maxLongSide: Int = MAX_GALLERY_LONG_SIDE): Bitmap? {
        return try {
            val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longSide = max(w, h)
                    if (longSide > maxLongSide) {
                        val scale = maxLongSide.toFloat() / longSide
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                decodeLegacy(context, uri, maxLongSide)
            }
            decoded?.let { bmp ->
                val software = if (bmp.config != Bitmap.Config.ARGB_8888) {
                    val copy = bmp.copy(Bitmap.Config.ARGB_8888, false)
                    bmp.recycle()
                    copy
                } else {
                    bmp
                }
                ensureLandscape(software)
            }
        } catch (oom: OutOfMemoryError) {
            InkLog.e("ImageIo", "OOM decoding gallery URI", oom)
            throw oom
        } catch (t: Throwable) {
            InkLog.e("ImageIo", "Failed decoding gallery URI", t)
            null
        }
    }

    /** Rotates portrait bitmaps 90 degrees so the sheet is always landscape. */
    fun ensureLandscape(bitmap: Bitmap): Bitmap {
        if (bitmap.height <= bitmap.width) return bitmap
        val rotated = rotate(bitmap, 90f)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    fun rotate(bitmap: Bitmap, degrees: Float): Bitmap {
        val norm = ((degrees % 360f) + 360f) % 360f
        if (norm < 0.5f) return bitmap
        val m = Matrix().apply { postRotate(norm) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    private fun decodeLegacy(context: Context, uri: Uri, maxLongSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / sample > maxLongSide) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val deg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (deg == 0f) return bmp
        val rotated = rotate(bmp, deg)
        if (rotated !== bmp) bmp.recycle()
        return rotated
    }
}
