package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Output of RULES strip OCR. */
data class OcrStripOutput(
    val rawText: String,
    val elapsedMs: Long,
    val skippedEmpty: Boolean,
)

/**
 * Bundled ML Kit Latin OCR runner restricted strictly to the top RULES strip (Part G13).
 */
class OcrRuleReader {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Reads text from the top [Config.RULES_STRIP_PX] rows of [warped].
     * Binarizes ink -> black and paper -> white, upscales x2, skips OCR when no ink is present.
     */
    suspend fun readStrip(warped: Bitmap): OcrStripOutput = withContext(Dispatchers.Default) {
        val stripH = Config.RULES_STRIP_PX.coerceAtMost(warped.height)
        val w = warped.width
        val pixels = IntArray(w * stripH)
        warped.getPixels(pixels, 0, w, 0, 0, w, stripH)

        // Reuse InkMasker block-max brightness logic on the strip itself.
        val gray = IntArray(pixels.size)
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            gray[i] = (299 * r + 587 * g + 114 * b) / 1000
        }
        val bg = InkMasker.computeBlockMaxBackground(gray, w, stripH, Config.BLOCKMAX_BLOCK_PX)
        val bwPixels = IntArray(pixels.size)
        var inkCount = 0
        for (i in pixels.indices) {
            val isInk = gray[i] < Config.INK_RATIO * bg[i]
            if (isInk) {
                inkCount++
                bwPixels[i] = Color.BLACK
            } else {
                bwPixels[i] = Color.WHITE
            }
        }

        if (inkCount < MIN_STRIP_INK_PX) {
            return@withContext OcrStripOutput("", 0L, skippedEmpty = true)
        }

        val bw = Bitmap.createBitmap(bwPixels, w, stripH, Bitmap.Config.ARGB_8888)
        val upscaled = Bitmap.createScaledBitmap(bw, w * 2, stripH * 2, true)
        if (upscaled !== bw) bw.recycle()

        val startMs = SystemClock.elapsedRealtime()
        try {
            val text = withTimeoutOrNull(Config.OCR_TIMEOUT_MS) {
                suspendCancellableCoroutine<String> { cont ->
                    recognizer.process(InputImage.fromBitmap(upscaled, 0))
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result.text.trim())
                        }
                        .addOnFailureListener { err ->
                            InkLog.w("OcrRuleReader", "ML Kit OCR failed", err)
                            if (cont.isActive) cont.resume("")
                        }
                }
            } ?: run {
                InkLog.w("OcrRuleReader", "ML Kit OCR timed out after ${Config.OCR_TIMEOUT_MS} ms")
                ""
            }
            val elapsed = SystemClock.elapsedRealtime() - startMs
            InkLog.i("OcrRuleReader", "strip OCR='$text' ms=$elapsed ink=$inkCount")
            OcrStripOutput(text, elapsed, skippedEmpty = false)
        } catch (t: Throwable) {
            InkLog.w("OcrRuleReader", "OCR exception", t)
            OcrStripOutput("", SystemClock.elapsedRealtime() - startMs, skippedEmpty = false)
        } finally {
            upscaled.recycle()
        }
    }

    /** Releases the underlying ML Kit client. */
    fun close() {
        runCatching { recognizer.close() }
    }

    companion object {
        private const val MIN_STRIP_INK_PX = 25
    }
}
