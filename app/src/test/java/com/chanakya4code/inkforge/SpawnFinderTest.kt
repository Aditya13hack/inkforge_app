package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.vision.SpawnFinder
import com.chanakya4code.inkforge.vision.SpawnSearchResult
import com.chanakya4code.inkforge.vision.WallRectBuilder
import org.junit.Assert.assertTrue
import org.junit.Test

class SpawnFinderTest {
    @Test
    fun findsValidSpawnAboveFloorAndReturnsNoGroundOnEmptyCanvas() {
        val emptyMask = ByteArray(Config.CANVAS_W * Config.CANVAS_H)
        val emptyGrid = WallRectBuilder.build(emptyMask)
        assertTrue(SpawnFinder.find(emptyGrid) is SpawnSearchResult.NoGround)

        val floorMask = ByteArray(Config.CANVAS_W * Config.CANVAS_H)
        for (y in 600 until 620) {
            for (x in 50 until 700) floorMask[y * Config.CANVAS_W + x] = 1
        }
        val floorGrid = WallRectBuilder.build(floorMask)
        val result = SpawnFinder.find(floorGrid)
        assertTrue(result is SpawnSearchResult.Found)
        val found = result as SpawnSearchResult.Found
        assertTrue(found.normX in 0.09f..0.51f)
        assertTrue(found.normY < 600f / Config.CANVAS_H)
        assertTrue(found.normY > Config.RULES_STRIP_PX.toFloat() / Config.CANVAS_H)
    }
}
