package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.os.SystemClock
import com.chanakya4code.inkforge.core.Config

/** Android-level result of the slow analysis pass (Part G). */
class AnalysisResult(
    val warped: Bitmap,
    val stripBitmap: Bitmap,
    val core: CoreAnalysisResult,
    val rulesOcr: RuleMappingResult,
    val ocrText: String,
    val timings: VisionTimings,
) {
    /** Releases owned bitmaps once no longer referenced by Review / Debug screens. */
    fun recycle() {
        if (!warped.isRecycled) warped.recycle()
        if (!stripBitmap.isRecycled) stripBitmap.recycle()
    }
}

/**
 * Splits slow image analysis (`analyze`) from fast blueprint construction (`build`).
 * [analyzePixels] is pure Kotlin and runs directly in JVM unit tests.
 */
object LevelAnalyzer {
    /** Pure-Kotlin analysis core running on ARGB IntArray pixels without Android APIs. */
    fun analyzePixels(
        argb: IntArray,
        width: Int = Config.CANVAS_W,
        height: Int = Config.CANVAS_H,
        warpMs: Long = 0L,
    ): CoreAnalysisResult {
        val t0 = System.nanoTime()
        val mask = InkMasker.process(argb, width, height)
        val t1 = System.nanoTime()
        val components = ConnectedComponents.label(mask.inkMask, mask.colorClass, width, height)
        val t2 = System.nanoTime()
        val partition = CandidateFinder.partition(components.blobs, width, height)
        val t3 = System.nanoTime()

        return CoreAnalysisResult(
            width = width,
            height = height,
            argb = argb,
            mask = mask,
            components = components,
            colorObjects = partition.colorObjects,
            candidates = partition.candidates,
            timings = VisionTimings(
                warpMs = warpMs,
                maskMs = (t1 - t0) / 1_000_000L,
                componentsMs = (t2 - t1) / 1_000_000L,
                candidatesMs = (t3 - t2) / 1_000_000L,
            ),
        )
    }

    /** Full Android slow analysis: perspective warp -> mask/components/candidates -> RULES strip crop. */
    fun analyze(
        source: Bitmap,
        quad: FloatArray = PerspectiveWarper.guideQuad(source.width, source.height),
        ocrText: String = "",
        ocrMs: Long = 0L,
    ): AnalysisResult {
        val warpStart = SystemClock.elapsedRealtime()
        val warped = PerspectiveWarper.warp(source, quad)
        val warpMs = SystemClock.elapsedRealtime() - warpStart

        val pixels = IntArray(Config.CANVAS_W * Config.CANVAS_H)
        warped.getPixels(pixels, 0, Config.CANVAS_W, 0, 0, Config.CANVAS_W, Config.CANVAS_H)

        val core = analyzePixels(pixels, Config.CANVAS_W, Config.CANVAS_H, warpMs)
        val stripBitmap = Bitmap.createBitmap(warped, 0, 0, Config.CANVAS_W, Config.RULES_STRIP_PX)
        val ruleResult = RuleKeywordMapper.map(ocrText)
        val timings = core.timings.copy(ocrMs = ocrMs)

        return AnalysisResult(
            warped = warped,
            stripBitmap = stripBitmap,
            core = core,
            rulesOcr = ruleResult,
            ocrText = ocrText,
            timings = timings,
        )
    }
}
