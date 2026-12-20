package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.CompileStats
import com.chanakya4code.inkforge.domain.HeroSpec
import com.chanakya4code.inkforge.domain.LevelBlueprint
import com.chanakya4code.inkforge.domain.PhysicsSpec
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.CoordinateMapper
import com.chanakya4code.inkforge.game.JBox2dWorldBuilder
import com.chanakya4code.inkforge.game.WorldRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JBox2dWorldBuilderTest {
    private fun blueprint(restitution: Float = 0f): LevelBlueprint {
        val ground = CoordinateMapper.worldToNRect(WorldRect(8f, 0.5f, 16f, 1f))
        val platform = CoordinateMapper.worldToNRect(WorldRect(10f, 3f, 2f, 0.4f))
        val spawn = CoordinateMapper.worldToN(4f, 4f)
        return LevelBlueprint(
            id = "test-world",
            createdAtMs = 0L,
            missionTitle = "Test",
            missionIntro = "Test",
            theme = Theme.PAPER_DAY,
            physics = PhysicsSpec(restitution = restitution),
            hero = HeroSpec(spawn.x, spawn.y),
            goal = null,
            objects = emptyList(),
            wallRects = listOf(ground, platform),
            rules = emptyList(),
            stats = CompileStats(0f, 0, 0, 2, 0L, null, false, "none"),
        )
    }

    @Test
    fun heroFallsAndRestsOnGroundAndWallRestitutionMatches() {
        val bouncy = JBox2dWorldBuilder.build(blueprint(restitution = 0.85f))
        assertEquals(2, bouncy.wallRectCount)

        // Check wall fixtures include 2 level rects + 2 invisible containment boundaries.
        var fixtureCount = 0
        var bouncyFound = false
        var f = bouncy.wallBody.fixtureList
        while (f != null) {
            fixtureCount++
            if (kotlin.math.abs(f.restitution - 0.85f) < 1e-4f) bouncyFound = true
            f = f.next
        }
        assertEquals(4, fixtureCount)
        assertTrue(bouncyFound)

        // Confirm restitution actually bounces the hero higher than non-bouncy ground.
        var maxBounceY = 0f
        var sawGroundContact = false
        repeat(240) {
            bouncy.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
            if (bouncy.heroBody.linearVelocity.y > 1f) sawGroundContact = true
            if (sawGroundContact && bouncy.heroBody.position.y > maxBounceY) {
                maxBounceY = bouncy.heroBody.position.y
            }
        }
        assertTrue("Expected bouncy hero to rebound above rest height, got $maxBounceY", maxBounceY > 2.0f)

        // With restitution = 0, hero settles cleanly onto the ground surface.
        val solid = JBox2dWorldBuilder.build(blueprint(restitution = 0f))
        repeat(240) {
            solid.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
        }
        assertEquals(1f + Config.HERO_RADIUS_M, solid.heroBody.position.y, 0.03f)
    }

    @Test
    fun leftBoundaryContainsHero() {
        val built = JBox2dWorldBuilder.build(blueprint())
        built.heroBody.linearVelocity = org.jbox2d.common.Vec2(-20f, 0f)
        repeat(120) {
            built.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
        }
        assertTrue(built.heroBody.position.x >= Config.HERO_RADIUS_M - 0.05f)
    }
}
