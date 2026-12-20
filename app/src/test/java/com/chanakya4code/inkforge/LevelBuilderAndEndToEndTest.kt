package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.vision.CandidateLabel
import com.chanakya4code.inkforge.vision.LevelAnalyzer
import com.chanakya4code.inkforge.vision.LevelBuilder
import com.chanakya4code.inkforge.vision.LevelValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelBuilderAndEndToEndTest {
    private fun rgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun fillRect(px: IntArray, w: Int, h: Int, x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        for (y in y0.coerceAtLeast(0) until y1.coerceAtMost(h)) {
            for (x in x0.coerceAtLeast(0) until x1.coerceAtMost(w)) {
                px[y * w + x] = color
            }
        }
    }

    @Test
    fun mapsRulesToClampedPhysicsSpec() {
        val spec = LevelBuilder.physicsFromRules(
            listOf(Rule.MOON_GRAVITY, Rule.ICE_FLOOR, Rule.BOUNCY, Rule.DOUBLE_SPEED, Rule.TINY_HERO)
        )
        assertEquals(Config.GRAVITY_MOON, spec.gravityY, 1e-4f)
        assertEquals(Surface.ICE, spec.surface)
        assertEquals(Config.RESTITUTION_BOUNCY, spec.restitution, 1e-4f)
        assertEquals(Config.SPEED_MULT_DOUBLE, spec.speedMultiplier, 1e-4f)
        assertEquals(Config.TINY_SCALE, spec.heroScale, 1e-4f)
    }

    @Test
    fun endToEndSyntheticSketchProducesValidPlayableWorld() {
        val w = Config.CANVAS_W
        val h = Config.CANVAS_H
        val pixels = IntArray(w * h) { rgb(248, 245, 236) }

        // Continuous black floor across the bottom.
        fillRect(pixels, w, h, 40, 580, 1240, 600, rgb(20, 20, 20))
        // Two separate non-colour candidate doodles above the floor to test multiple-HERO demotion.
        fillRect(pixels, w, h, 140, 500, 180, 550, rgb(20, 20, 20))
        fillRect(pixels, w, h, 700, 500, 740, 550, rgb(20, 20, 20))
        // Yellow coin floating above floor.
        fillRect(pixels, w, h, 500, 480, 540, 520, rgb(240, 205, 15))
        // Green goal flag on right side (gap above floor).
        fillRect(pixels, w, h, 1080, 460, 1140, 555, rgb(40, 175, 65))

        val analysis = LevelAnalyzer.analyzePixels(pixels, w, h)
        assertTrue(analysis.candidates.size >= 2)
        val labels = mapOf(
            analysis.candidates[0].id to CandidateLabel(ObjectType.HERO, 0.9f, LabelSource.USER),
            analysis.candidates[1].id to CandidateLabel(ObjectType.HERO, 0.5f, LabelSource.USER),
        )
        val built = LevelBuilder.buildCore(
            analysis = analysis,
            candidateLabels = labels,
            rules = listOf(Rule.MOON_GRAVITY),
        )

        assertTrue(LevelValidator.canPlay(built.issues))
        assertTrue(built.issues.any { it.code == "W_MULTIPLE_HEROES" })
        assertNotNull(built.blueprint.goal)
        assertTrue(built.blueprint.wallRects.isNotEmpty())
        assertTrue(built.blueprint.objects.any { it.type == ObjectType.COIN })

        // Load into a real JBox2D GameEngine and walk right on the generated floor!
        val engine = GameEngine(built.blueprint)
        val startX = engine.builtWorld.heroBody.position.x
        engine.tiltInput = 1f
        repeat(90) {
            engine.update(1f / 60f)
        }
        val endX = engine.builtWorld.heroBody.position.x
        assertTrue("Expected hero to walk right: start=$startX end=$endX", endX > startX + 1.5f)
    }
}
