package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import kotlin.math.max
import kotlin.math.min

/** Result of partitioning connected components into colour objects and AI doodle candidates. */
data class CandidatePartition(
    val colorObjects: List<ColorObject>,
    val candidates: List<CandidateBox>,
)

/**
 * Pure-Kotlin colour-object classifier (Part G7) and doodle candidate selector (Part G8).
 */
object CandidateFinder {
    private const val COLOR_PAD_PX = 2

    fun partition(
        blobs: List<BlobStats>,
        width: Int = Config.CANVAS_W,
        height: Int = Config.CANVAS_H,
    ): CandidatePartition {
        val colorObjects = mutableListOf<ColorObject>()
        val rawCandidates = mutableListOf<BlobStats>()

        for (blob in blobs) {
            val dominant = blob.dominantColor
            if (blob.colorFraction >= Config.COLOR_FRACTION_MIN && dominant != ColorClass.NONE) {
                val type = when (dominant) {
                    ColorClass.RED -> ObjectType.LAVA
                    ColorClass.GREEN -> ObjectType.GOAL
                    ColorClass.BLUE -> ObjectType.SPRING
                    ColorClass.YELLOW -> ObjectType.COIN
                    ColorClass.NONE -> ObjectType.WALL
                }
                colorObjects.add(
                    ColorObject(
                        blobId = blob.id,
                        type = type,
                        rect = bboxToNRect(blob.minX, blob.minY, blob.maxX, blob.maxY, width, height, COLOR_PAD_PX),
                        confidence = 1f,
                        source = LabelSource.COLOR,
                    )
                )
            } else if (isCandidate(blob)) {
                rawCandidates.add(blob)
            }
        }

        // Keep largest MAX_CANDIDATES by area, then renumber 1..N left-to-right by centroid x.
        val chosen = rawCandidates
            .sortedByDescending { it.area }
            .take(Config.MAX_CANDIDATES)
            .sortedBy { it.centroidX }

        val candidates = chosen.mapIndexed { index, blob ->
            CandidateBox(
                id = index + 1,
                blobId = blob.id,
                minX = blob.minX,
                minY = blob.minY,
                maxX = blob.maxX,
                maxY = blob.maxY,
                centroidX = blob.centroidX,
                centroidY = blob.centroidY,
                rect = bboxToNRect(blob.minX, blob.minY, blob.maxX, blob.maxY, width, height, padPx = 0),
            )
        }

        return CandidatePartition(colorObjects, candidates)
    }

    private fun isCandidate(blob: BlobStats): Boolean =
        blob.area >= Config.CANDIDATE_MIN_AREA_PX &&
            blob.width >= Config.CANDIDATE_MIN_SIDE_PX &&
            blob.height >= Config.CANDIDATE_MIN_SIDE_PX &&
            blob.width <= Config.CANDIDATE_MAX_W_PX &&
            blob.height <= Config.CANDIDATE_MAX_H_PX

    private fun bboxToNRect(
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int,
        width: Int,
        height: Int,
        padPx: Int,
    ): NRect {
        val x0 = max(0, minX - padPx).toFloat()
        val y0 = max(0, minY - padPx).toFloat()
        val x1 = min(width, maxX + 1 + padPx).toFloat()
        val y1 = min(height, maxY + 1 + padPx).toFloat()
        return NRect(
            cx = ((x0 + x1) * 0.5f) / width,
            cy = ((y0 + y1) * 0.5f) / height,
            w = (x1 - x0) / width,
            h = (y1 - y0) / height,
        )
    }
}
