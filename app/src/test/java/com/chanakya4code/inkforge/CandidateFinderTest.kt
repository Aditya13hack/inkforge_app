package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.vision.BlobStats
import com.chanakya4code.inkforge.vision.CandidateFinder
import com.chanakya4code.inkforge.vision.ColorClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateFinderTest {
    private fun blob(
        id: Int,
        minX: Int,
        minY: Int,
        w: Int,
        h: Int,
        area: Int = w * h,
        color: ColorClass = ColorClass.NONE,
        colorVotesCount: Int = 0,
    ): BlobStats {
        val votes = IntArray(ColorClass.entries.size)
        if (color != ColorClass.NONE) votes[color.ordinal] = colorVotesCount
        val cx = minX + w / 2L
        val cy = minY + h / 2L
        return BlobStats(
            id = id,
            area = area,
            minX = minX,
            minY = minY,
            maxX = minX + w - 1,
            maxY = minY + h - 1,
            sumX = cx * area,
            sumY = cy * area,
            colorVotes = votes,
        )
    }

    @Test
    fun enforcesThresholdsCapsAtTwelveAndNumbersLeftToRight() {
        val blobs = mutableListOf<BlobStats>()
        // Too small (side < 18) -> excluded.
        blobs.add(blob(1, 10, 200, 12, 30))
        // Too wide (> 320) -> excluded.
        blobs.add(blob(2, 10, 300, 400, 40))
        // Colour blob (RED) -> color object (LAVA), excluded from candidates.
        blobs.add(blob(3, 50, 400, 40, 40, color = ColorClass.RED, colorVotesCount = 800))
        // 15 valid blobs placed right-to-left with increasing area so largest 12 win.
        for (i in 0 until 15) {
            val size = 20 + i * 2
            blobs.add(blob(10 + i, minX = 1100 - i * 70, minY = 200, w = size, h = size))
        }

        val part = CandidateFinder.partition(blobs, Config.CANVAS_W, Config.CANVAS_H)
        assertEquals(1, part.colorObjects.size)
        assertEquals(ObjectType.LAVA, part.colorObjects[0].type)
        assertEquals(LabelSource.COLOR, part.colorObjects[0].source)

        assertEquals(Config.MAX_CANDIDATES, part.candidates.size)
        assertEquals((1..Config.MAX_CANDIDATES).toList(), part.candidates.map { it.id })
        // Strictly ordered left-to-right by centroidX.
        for (i in 0 until part.candidates.size - 1) {
            assertTrue(part.candidates[i].centroidX <= part.candidates[i + 1].centroidX)
        }
    }

    @Test
    fun mapsAllFourColorCodesDeterministically() {
        val blobs = listOf(
            blob(1, 10, 100, 30, 30, color = ColorClass.RED, colorVotesCount = 500),
            blob(2, 60, 100, 30, 30, color = ColorClass.GREEN, colorVotesCount = 500),
            blob(3, 110, 100, 30, 30, color = ColorClass.BLUE, colorVotesCount = 500),
            blob(4, 160, 100, 30, 30, color = ColorClass.YELLOW, colorVotesCount = 500),
        )
        val part = CandidateFinder.partition(blobs)
        assertEquals(
            listOf(ObjectType.LAVA, ObjectType.GOAL, ObjectType.SPRING, ObjectType.COIN),
            part.colorObjects.map { it.type },
        )
        assertTrue(part.candidates.isEmpty())
    }
}
