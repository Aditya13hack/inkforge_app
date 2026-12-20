package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.GameCommand
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.GravityPreset
import com.chanakya4code.inkforge.game.HeroController
import com.chanakya4code.inkforge.game.HeroSize
import com.chanakya4code.inkforge.game.SampleLevels
import com.chanakya4code.inkforge.game.SpeedPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCommandApplicationTest {
    @Test
    fun setGravityFlipScaleHeroAndResetToBlueprintWorkOnGameThread() {
        val blueprint = SampleLevels.demoLevel1()
        val engine = GameEngine(blueprint)
        val initialJumpHeight = HeroController.computeJumpHeight(engine.gravityMagnitude)

        engine.enqueue(GameCommand.SetGravity(GravityPreset.MOON))
        engine.enqueue(GameCommand.SetGravity(GravityPreset.FLIP))
        engine.enqueue(GameCommand.SetSurface(Surface.ICE))
        engine.enqueue(GameCommand.SetSpeed(SpeedPreset.DOUBLE))
        engine.enqueue(GameCommand.SetTheme(Theme.NEON_NIGHT))
        engine.enqueue(GameCommand.ScaleHero(HeroSize.TINY))
        engine.update(1f / 60f)

        assertEquals(Config.GRAVITY_MOON, engine.gravityMagnitude, 1e-4f)
        assertEquals(-1, engine.gravitySign)
        assertTrue(engine.builtWorld.world.gravity.y > 0f)
        assertTrue(HeroController.computeJumpHeight(engine.gravityMagnitude) > initialJumpHeight)
        assertEquals(Surface.ICE, engine.baseSurface)
        assertEquals(Config.SPEED_MULT_DOUBLE, engine.speedMultiplier, 1e-4f)
        assertEquals(Theme.NEON_NIGHT, engine.theme)
        assertTrue(engine.themeOverridden)
        assertEquals(Config.HERO_RADIUS_M * Config.TINY_SCALE, engine.builtWorld.heroRadius, 1e-4f)

        val posBeforeReset = engine.builtWorld.heroBody.position.x
        engine.enqueue(GameCommand.ResetToBlueprint)
        engine.update(1f / 60f)

        assertEquals(blueprint.physics.gravityY, engine.gravityMagnitude, 1e-4f)
        assertEquals(1, engine.gravitySign)
        assertEquals(blueprint.physics.surface, engine.baseSurface)
        assertEquals(blueprint.physics.speedMultiplier, engine.speedMultiplier, 1e-4f)
        assertEquals(blueprint.theme, engine.theme)
        assertEquals(Config.HERO_RADIUS_M, engine.builtWorld.heroRadius, 1e-4f)
        // Position preserved (did not jump back to spawn).
        assertEquals(posBeforeReset, engine.builtWorld.heroBody.position.x, 0.2f)
    }
}
