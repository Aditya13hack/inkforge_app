package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule

/** Hue-classified colour buckets used by deterministic colour-code fallback (Part G3 / G7). */
enum class ColorClass {
    NONE,
    RED,
    YELLOW,
    GREEN,
    BLUE,
}

/** Per-blob connected-component statistics (Part G6). */
data class BlobStats(
    val id: Int,
    val area: Int,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val sumX: Long,
    val sumY: Long,
    val colorVotes: IntArray, // indexed by ColorClass.ordinal (1..4 used)
) {
    val width: Int get() = maxX - minX + 1
    val height: Int get() = maxY - minY + 1
    val centroidX: Float get() = sumX.toFloat() / area.coerceAtLeast(1)
    val centroidY: Float get() = sumY.toFloat() / area.coerceAtLeast(1)

    val colorVoteSum: Int
        get() = colorVotes[ColorClass.RED.ordinal] +
            colorVotes[ColorClass.YELLOW.ordinal] +
            colorVotes[ColorClass.GREEN.ordinal] +
            colorVotes[ColorClass.BLUE.ordinal]

    val colorFraction: Float
        get() = colorVoteSum.toFloat() / area.coerceAtLeast(1)

    val dominantColor: ColorClass
        get() {
            var best = ColorClass.NONE
            var bestCount = 0
            for (c in listOf(ColorClass.RED, ColorClass.YELLOW, ColorClass.GREEN, ColorClass.BLUE)) {
                val count = colorVotes[c.ordinal]
                if (count > bestCount) {
                    bestCount = count
                    best = c
                }
            }
            return best
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BlobStats) return false
        return id == other.id && area == other.area && minX == other.minX && minY == other.minY &&
            maxX == other.maxX && maxY == other.maxY && sumX == other.sumX && sumY == other.sumY &&
            colorVotes.contentEquals(other.colorVotes)
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + area
        result = 31 * result + minX
        result = 31 * result + minY
        result = 31 * result + maxX
        result = 31 * result + maxY
        result = 31 * result + colorVotes.contentHashCode()
        return result
    }
}

/** Deterministic colour-coded object detected from a coloured blob (Part G7). */
data class ColorObject(
    val blobId: Int,
    val type: ObjectType,
    val rect: NRect,
    val confidence: Float = 1f,
    val source: LabelSource = LabelSource.COLOR,
)

/** Non-colour doodle candidate sent to AI or edited manually on Review (Part G8). */
data class CandidateBox(
    val id: Int, // 1..N ordered left-to-right by centroid x
    val blobId: Int,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val centroidX: Float,
    val centroidY: Float,
    val rect: NRect,
)

/** Output of [InkMasker.process] on a 1280x720 (or arbitrary w*h) ARGB pixel array. */
class MaskResult(
    val width: Int,
    val height: Int,
    val gray: IntArray,
    val bg: IntArray,
    val inkMask: ByteArray, // 1 = ink, 0 = background
    val colorClass: ByteArray, // ColorClass.ordinal
    val inkPixelCount: Int,
    val inkRatio: Float,
    val stripInkCount: Int,
)

/** Output of [ConnectedComponents.label]. */
class ComponentsResult(
    val labels: IntArray,
    val blobs: List<BlobStats>,
)

/** Output of [WallRectBuilder.build]. */
data class WallGridResult(
    val rects: List<NRect>,
    val cellPx: Int,
    val gridW: Int,
    val gridH: Int,
    val dilatedCells: ByteArray,
    val exceededMaxRects: Boolean,
)

/** Output of [RuleKeywordMapper.map]. */
data class RuleMappingResult(
    val rules: List<Rule>,
    val conflictPairs: List<Pair<Rule, Rule>>,
)

/** Per-stage vision timings in milliseconds (Part G16). */
data class VisionTimings(
    val warpMs: Long = 0L,
    val maskMs: Long = 0L,
    val componentsMs: Long = 0L,
    val candidatesMs: Long = 0L,
    val ocrMs: Long = 0L,
    val buildMs: Long = 0L,
) {
    val analyzeTotalMs: Long get() = warpMs + maskMs + componentsMs + candidatesMs
}

/** Label assignment override for a candidate id (from AI or user edits). */
data class CandidateLabel(
    val type: ObjectType,
    val confidence: Float = 1f,
    val source: LabelSource,
)

/** Pixel-level analysis result usable on the plain JVM without Android classes. */
class CoreAnalysisResult(
    val width: Int,
    val height: Int,
    val argb: IntArray,
    val mask: MaskResult,
    val components: ComponentsResult,
    val colorObjects: List<ColorObject>,
    val candidates: List<CandidateBox>,
    val timings: VisionTimings,
)
