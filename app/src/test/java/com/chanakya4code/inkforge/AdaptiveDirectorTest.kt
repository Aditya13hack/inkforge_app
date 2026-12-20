package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.game.AdaptiveDirector
import com.chanakya4code.inkforge.game.DirectorReaction
import com.chanakya4code.inkforge.game.RuntimeCheckpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDirectorTest {
    @Test
    fun addsCheckpointAfterTwoClusteredDeathsUsingOldestSafeSample() {
        val director = AdaptiveDirector(spawnX = 2f)
        // Oldest sample behind spawn (x=1f) must be skipped; oldest valid >= 2 m away from death (8.5f) is (4f, 1.5f).
        director.recordSampleDirect(1.0f, 1.5f)
        director.recordSampleDirect(4.0f, 1.5f)
        director.recordSampleDirect(6.0f, 1.5f)
        director.recordSampleDirect(8.0f, 1.5f)

        val first = director.onDeath(8.5f, 1.0f, emptyList())
        assertTrue(first.isEmpty())

        val second = director.onDeath(8.9f, 1.0f, emptyList())
        assertEquals(1, second.size)
        val cp = second[0] as DirectorReaction.AddCheckpoint
        assertEquals(4.0f, cp.x, 1e-4f)
        assertTrue(cp.caption.contains("rule-based", ignoreCase = true))

        // No duplicate checkpoint within 3 m before death cluster.
        val third = director.onDeath(8.7f, 1.0f, listOf(RuntimeCheckpoint(7.0f, 1.5f)))
        assertTrue(third.none { it is DirectorReaction.AddCheckpoint })
    }

    @Test
    fun enablesEnemyAssistOnceAfterFiveTotalDeaths() {
        val director = AdaptiveDirector(spawnX = 1f)
        var assistCount = 0
        repeat(4) {
            assistCount += director.onDeath(2f + it * 4f, 1f, emptyList())
                .count { r -> r is DirectorReaction.AssistEnemies }
        }
        assertEquals(0, assistCount)

        val fifth = director.onDeath(15f, 1f, emptyList()).filterIsInstance<DirectorReaction.AssistEnemies>()
        assertEquals(1, fifth.size)
        assertEquals(0.8f, fifth[0].speedFactor, 1e-4f)
        assertTrue(fifth[0].caption.contains("rule-based", ignoreCase = true))

        val sixth = director.onDeath(15f, 1f, emptyList()).filterIsInstance<DirectorReaction.AssistEnemies>()
        assertTrue(sixth.isEmpty())
    }
}
