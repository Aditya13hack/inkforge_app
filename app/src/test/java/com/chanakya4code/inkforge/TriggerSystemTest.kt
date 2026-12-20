package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.LevelObject
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.game.CoordinateMapper
import com.chanakya4code.inkforge.game.HeroController
import com.chanakya4code.inkforge.game.TriggerSystem
import com.chanakya4code.inkforge.game.WorldRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerSystemTest {
    private fun obj(id: Int, type: ObjectType, wr: WorldRect): LevelObject =
        LevelObject(id, type, CoordinateMapper.worldToNRect(wr), 1f, LabelSource.DEFAULT)

    @Test
    fun circleIntersectsRectEdgeCases() {
        val r = WorldRect(5f, 5f, 2f, 2f)
        assertTrue(TriggerSystem.circleIntersectsRect(5f, 5f, 0.3f, r))
        assertTrue(TriggerSystem.circleIntersectsRect(6.29f, 5f, 0.3f, r))
        assertFalse(TriggerSystem.circleIntersectsRect(6.35f, 5f, 0.3f, r))
    }

    @Test
    fun coinIsCollectedOnlyOnce() {
        val sys = TriggerSystem(listOf(obj(1, ObjectType.COIN, WorldRect(5f, 5f, 0.5f, 0.5f))), null)
        val first = sys.step(0.01f, 5f, 5f, 0.32f, 0f, 14f, 1, false)
        assertEquals(1, first.coinsCollected.size)
        val second = sys.step(0.01f, 5f, 5f, 0.32f, 0f, 14f, 1, false)
        assertEquals(0, second.coinsCollected.size)
    }

    @Test
    fun hazardShrinksAndRespectsInvulnerability() {
        val lavaRect = WorldRect(5f, 5f, 2f, 1f)
        val shrunk = TriggerSystem.shrinkRect(lavaRect, Config.HAZARD_SHRINK)
        assertEquals(2f * (1f - 2f * Config.HAZARD_SHRINK), shrunk.w, 1e-4f)

        val sys = TriggerSystem(listOf(obj(1, ObjectType.LAVA, lavaRect)), null)
        // Outer edge outside shrunk rect must NOT kill.
        val edge = sys.step(0.01f, 3.85f, 5f, 0.1f, 0f, 14f, 1, false)
        assertFalse(edge.hitHazard)
        // Center kills when vulnerable, ignored when invulnerable.
        assertTrue(sys.step(0.01f, 5f, 5f, 0.32f, 0f, 14f, 1, false).hitHazard)
        assertFalse(sys.step(0.01f, 5f, 5f, 0.32f, 0f, 14f, 1, true).hitHazard)
    }

    @Test
    fun springBouncesOnceAndEnforcesCooldown() {
        val sys = TriggerSystem(listOf(obj(1, ObjectType.SPRING, WorldRect(5f, 2f, 0.8f, 0.4f))), null)
        val hit = sys.step(0.01f, 5f, 2.3f, 0.32f, -2f, 14f, 1, false)
        assertTrue(hit.bouncedSpring)
        assertEquals(HeroController.computeSpringSpeed(14f), hit.newVy!!, 1e-4f)

        // Immediate retry inside 0.15s cooldown must NOT trigger again.
        val duringCd = sys.step(0.05f, 5f, 2.3f, 0.32f, -2f, 14f, 1, false)
        assertFalse(duringCd.bouncedSpring)
        assertNull(duringCd.newVy)

        // After cooldown expires, triggers again.
        val afterCd = sys.step(0.12f, 5f, 2.3f, 0.32f, -2f, 14f, 1, false)
        assertTrue(afterCd.bouncedSpring)
        assertNotNull(afterCd.newVy)
    }

    @Test
    fun goalUsesTwentyPercentExpansion() {
        val goal = CoordinateMapper.worldToNRect(WorldRect(10f, 2f, 1f, 1f))
        val sys = TriggerSystem(emptyList(), goal)
        // Unexpanded edge is 10.5; expanded edge is 10.6 -> hero center at 10.7 with r=0.2 overlaps.
        assertTrue(sys.step(0.01f, 10.7f, 2f, 0.2f, 0f, 14f, 1, false).reachedGoal)
        assertFalse(sys.step(0.01f, 11.2f, 2f, 0.2f, 0f, 14f, 1, false).reachedGoal)
    }
}
