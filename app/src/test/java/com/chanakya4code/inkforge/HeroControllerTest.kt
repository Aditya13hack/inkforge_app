package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.CompileStats
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.HeroSpec
import com.chanakya4code.inkforge.domain.LevelBlueprint
import com.chanakya4code.inkforge.domain.PhysicsSpec
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.CoordinateMapper
import com.chanakya4code.inkforge.game.HeroController
import com.chanakya4code.inkforge.game.JBox2dWorldBuilder
import com.chanakya4code.inkforge.game.RayHit
import com.chanakya4code.inkforge.game.WallRaycaster
import com.chanakya4code.inkforge.game.WorldRect
import org.jbox2d.common.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroControllerTest {
    private fun flatLevel(gravity: Float = Config.GRAVITY_DEFAULT, power: HeroPower = HeroPower.NONE): LevelBlueprint {
        val ground = CoordinateMapper.worldToNRect(WorldRect(8f, 0.5f, 16f, 1f))
        val spawn = CoordinateMapper.worldToN(8f, 1f + Config.HERO_RADIUS_M)
        return LevelBlueprint(
            id = "flat",
            createdAtMs = 0L,
            missionTitle = "Flat",
            missionIntro = "Flat",
            theme = Theme.PAPER_DAY,
            physics = PhysicsSpec(gravityY = gravity),
            hero = HeroSpec(spawn.x, spawn.y, power = power),
            goal = null,
            objects = emptyList(),
            wallRects = listOf(ground),
            rules = emptyList(),
            stats = CompileStats(0f, 0, 0, 1, 0L, null, false, "none"),
        )
    }

    private fun measureApexHeight(gravity: Float): Float {
        val built = JBox2dWorldBuilder.build(flatLevel(gravity))
        val controller = HeroController()
        val startY = built.heroBody.position.y
        var maxY = startY

        // Settle on ground briefly, then press jump once.
        repeat(10) {
            controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, built.wallRaycaster(), 0f, false, false, gravity, 1, Surface.NORMAL, false, 1f)
            built.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
        }
        val settledY = built.heroBody.position.y
        var first = true
        repeat(360) {
            controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, built.wallRaycaster(), 0f, first, false, gravity, 1, Surface.NORMAL, false, 1f)
            first = false
            built.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
            if (built.heroBody.position.y > maxY) maxY = built.heroBody.position.y
        }
        return maxY - settledY
    }

    @Test
    fun jumpApexMatchesFormulaForDefaultMoonAndHeavyGravity() {
        for (g in listOf(14f, 3.5f, 24f)) {
            val expected = HeroController.computeJumpHeight(g)
            val measured = measureApexHeight(g)
            assertEquals("g=$g expected=$expected measured=$measured", expected, measured, expected * 0.15f)
        }
    }

    @Test
    fun coyoteTimeAllowsJumpJustAfterLeavingLedge() {
        val built = JBox2dWorldBuilder.build(flatLevel())
        val controller = HeroController()
        val groundRay = WallRaycaster { x1, _, _, _ -> RayHit(x1, 1f, 0.5f) }
        val airRay = WallRaycaster { _, _, _, _ -> null }

        // Frame on ground arms coyote timer.
        controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, groundRay, 0f, false, false, 14f, 1, Surface.NORMAL, false, 1f)
        // Wait 0.06s (< COYOTE_S = 0.10s) in air without jumping.
        controller.step(0.06f, built.heroBody, built.heroRadius, airRay, 0f, false, false, 14f, 1, Surface.NORMAL, false, 1f)
        val outcome = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, airRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertTrue(outcome.jumped)
        assertTrue(built.heroBody.linearVelocity.y > 0f)
    }

    @Test
    fun jumpBufferFiresImmediatelyOnLanding() {
        val built = JBox2dWorldBuilder.build(flatLevel())
        val controller = HeroController()
        val airRay = WallRaycaster { _, _, _, _ -> null }
        val groundRay = WallRaycaster { x1, _, _, _ -> RayHit(x1, 1f, 0.5f) }

        controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, airRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        val outcome = controller.step(0.05f, built.heroBody, built.heroRadius, groundRay, 0f, false, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertTrue(outcome.jumped)
    }

    @Test
    fun doubleJumpWorksOnceInAirAndResetsOnGround() {
        val built = JBox2dWorldBuilder.build(flatLevel(power = HeroPower.DOUBLE_JUMP))
        val controller = HeroController(HeroPower.DOUBLE_JUMP)
        val groundRay = WallRaycaster { x1, _, _, _ -> RayHit(x1, 1f, 0.5f) }
        val airRay = WallRaycaster { _, _, _, _ -> null }

        // Land & ground jump (clears coyote).
        val j1 = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, groundRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertTrue(j1.jumped)
        // Consume air jump once.
        val j2 = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, airRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertTrue(j2.doubleJumped)
        // Second air press must NOT jump.
        val j3 = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, airRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertFalse(j3.doubleJumped)
        assertFalse(j3.jumped)
        // Touch ground -> air jump available again.
        controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, groundRay, 0f, false, false, 14f, 1, Surface.NORMAL, false, 1f)
        controller.step(0.2f, built.heroBody, built.heroRadius, airRay, 0f, false, false, 14f, 1, Surface.NORMAL, false, 1f)
        val j4 = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, airRay, 0f, true, false, 14f, 1, Surface.NORMAL, false, 1f)
        assertTrue(j4.doubleJumped)
    }

    @Test
    fun iceSlidesLongerThanNormalSurface() {
        val normalDist = stoppingDistance(Surface.NORMAL)
        val iceDist = stoppingDistance(Surface.ICE)
        assertTrue("Expected ice ($iceDist) > normal ($normalDist)", iceDist > normalDist * 5f)
    }

    private fun stoppingDistance(surface: Surface): Float {
        val built = JBox2dWorldBuilder.build(flatLevel())
        val controller = HeroController()
        val groundRay = WallRaycaster { x1, _, _, _ -> RayHit(x1, 1f, 0.5f) }
        built.heroBody.linearVelocity = Vec2(5f, 0f)
        val startX = built.heroBody.position.x
        repeat(120) {
            controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, groundRay, 0f, false, false, 14f, 1, surface, false, 1f)
            built.world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
        }
        return built.heroBody.position.x - startX
    }

    @Test
    fun flippedGravityJumpsDownward() {
        val built = JBox2dWorldBuilder.build(flatLevel())
        val controller = HeroController()
        val ceilingRay = WallRaycaster { x1, _, _, _ -> RayHit(x1, 5f, 0.5f) }
        val outcome = controller.step(Config.PHYSICS_DT, built.heroBody, built.heroRadius, ceilingRay, 0f, true, false, 14f, -1, Surface.NORMAL, false, 1f)
        assertTrue(outcome.jumped)
        assertTrue(built.heroBody.linearVelocity.y < 0f)
    }
}
