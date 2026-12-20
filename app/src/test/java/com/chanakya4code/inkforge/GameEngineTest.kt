package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.domain.GamePhase
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.SampleLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression test ensuring GameEngine initializes cleanly for both sample levels before stepping.
 */
class GameEngineTest {
    @Test
    fun sampleLevelsInitializeAndStepWithoutCrash() {
        for (level in listOf(SampleLevels.demoLevel1(), SampleLevels.demoLevel2())) {
            val engine = GameEngine(level)
            val snap = engine.snapshot.value
            assertEquals(GamePhase.PLAYING, snap.phase)
            assertEquals(level.missionTitle, snap.levelTitle)
            assertEquals(level.theme, snap.theme)
            assertTrue(snap.coinsTotal > 0)

            repeat(30) { engine.update(1f / 60f) }
            assertEquals(GamePhase.PLAYING, engine.snapshot.value.phase)
            assertTrue(engine.snapshot.value.elapsedSec > 0f)
        }
    }
}
