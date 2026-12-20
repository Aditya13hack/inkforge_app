package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import org.jbox2d.callbacks.RayCastCallback
import org.jbox2d.collision.shapes.CircleShape
import org.jbox2d.collision.shapes.PolygonShape
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.BodyDef
import org.jbox2d.dynamics.BodyType
import org.jbox2d.dynamics.Fixture
import org.jbox2d.dynamics.FixtureDef
import org.jbox2d.dynamics.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 0 Spike A: verifies JBox2D 2.2.1.1 APIs used by InkForge AI on the JVM.
 */
class SpikeAJBox2dTest {
    @Test
    fun dynamicCircleRestsOnStaticBoxAndRaycastHits() {
        val world = World(Vec2(0f, -Config.GRAVITY_DEFAULT))

        val groundHalfW = 4f
        val groundHalfH = 0.5f
        val groundCenter = Vec2(8f, 1f)
        val groundTopY = groundCenter.y + groundHalfH

        val groundBody = world.createBody(BodyDef().apply {
            type = BodyType.STATIC
            position.set(0f, 0f)
        })
        val groundShape = PolygonShape().apply {
            setAsBox(groundHalfW, groundHalfH, groundCenter, 0f)
        }
        val groundFixtureDef = FixtureDef().apply {
            shape = groundShape
            friction = 0.2f
            restitution = 0f
            isSensor = false
        }
        val groundFixture = groundBody.createFixture(groundFixtureDef)

        val heroRadius = Config.HERO_RADIUS_M
        val heroBody = world.createBody(BodyDef().apply {
            type = BodyType.DYNAMIC
            position.set(8f, 4f)
            fixedRotation = true
            bullet = true
        })
        val heroShape = CircleShape().apply {
            m_radius = heroRadius
        }
        heroBody.createFixture(FixtureDef().apply {
            shape = heroShape
            density = 1f
            friction = 0.1f
            restitution = 0f
        })
        heroBody.setAwake(true)

        repeat(240) {
            world.step(Config.PHYSICS_DT, Config.VEL_ITERS, Config.POS_ITERS)
        }

        val expectedRestY = groundTopY + heroRadius
        assertEquals(expectedRestY, heroBody.position.y, 0.03f)
        assertTrue(heroBody.isFixedRotation)
        assertTrue(heroBody.isBullet)

        var hitFixture: Fixture? = null
        var hitY = Float.NaN
        world.raycast(
            RayCastCallback { fixture, point, _, fraction ->
                hitFixture = fixture
                hitY = point.y
                fraction
            },
            Vec2(8f, heroBody.position.y),
            Vec2(8f, 0f),
        )

        assertEquals(groundFixture, hitFixture)
        assertEquals(groundTopY, hitY, 0.02f)
    }
}
