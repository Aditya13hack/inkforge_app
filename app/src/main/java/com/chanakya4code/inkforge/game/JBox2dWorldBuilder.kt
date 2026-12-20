package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LevelBlueprint
import org.jbox2d.callbacks.RayCastCallback
import org.jbox2d.collision.shapes.CircleShape
import org.jbox2d.collision.shapes.PolygonShape
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.Body
import org.jbox2d.dynamics.BodyDef
import org.jbox2d.dynamics.BodyType
import org.jbox2d.dynamics.Fixture
import org.jbox2d.dynamics.FixtureDef
import org.jbox2d.dynamics.World

/** Nearest static wall hit returned by a raycast in world meters. */
data class RayHit(
    val x: Float,
    val y: Float,
    val fraction: Float,
)

/** Abstraction over wall raycasting so hero/enemy logic can be tested without JBox2D if needed. */
fun interface WallRaycaster {
    fun cast(x1: Float, y1: Float, x2: Float, y2: Float): RayHit?
}

/** Live JBox2D world handle owning only static wall fixtures and the dynamic hero body. */
class BuiltWorld(
    val world: World,
    val wallBody: Body,
    val heroBody: Body,
    val wallRectCount: Int,
    var heroRadius: Float,
) {
    /** Creates a wall-only raycaster ignoring the hero body's fixture. */
    fun wallRaycaster(): WallRaycaster = JBox2dWallRaycaster(world, heroBody)

    /** Replaces the hero circle fixture with a new radius and gently clears penetration. */
    fun rescaleHero(newRadius: Float, gravitySign: Int) {
        var existing: Fixture? = heroBody.fixtureList
        while (existing != null) {
            val next = existing.next
            heroBody.destroyFixture(existing)
            existing = next
        }
        heroRadius = newRadius
        heroBody.createFixture(createHeroFixtureDef(newRadius))
        val pos = heroBody.position
        heroBody.setTransform(Vec2(pos.x, pos.y + 0.05f * gravitySign), 0f)
        heroBody.setAwake(true)
    }
}

private class JBox2dWallRaycaster(
    private val world: World,
    private val ignoredBody: Body,
) : WallRaycaster {
    override fun cast(x1: Float, y1: Float, x2: Float, y2: Float): RayHit? {
        var closest: RayHit? = null
        world.raycast(
            RayCastCallback { fixture, point, _, fraction ->
                if (fixture.body === ignoredBody) {
                    return@RayCastCallback -1f
                }
                val current = closest
                if (current == null || fraction < current.fraction) {
                    closest = RayHit(point.x, point.y, fraction)
                }
                fraction
            },
            Vec2(x1, y1),
            Vec2(x2, y2),
        )
        return closest
    }
}

/**
 * Builds the minimal JBox2D world specified in Part I1 (walls + hero only).
 */
object JBox2dWorldBuilder {
    private const val BOUNDARY_THICKNESS_M = 1f
    private const val BOUNDARY_MIN_Y_M = -20f
    private const val BOUNDARY_MAX_Y_M = Config.WORLD_H_M + 20f

    fun build(blueprint: LevelBlueprint, gravitySign: Int = 1): BuiltWorld {
        val g = blueprint.physics.gravityY.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
        val restitution = blueprint.physics.restitution.coerceIn(0f, Config.RESTITUTION_MAX)
        val heroScale = blueprint.physics.heroScale.coerceIn(Config.TINY_SCALE, Config.GIANT_SCALE)
        val world = World(Vec2(0f, -g * gravitySign))

        val wallBody = world.createBody(BodyDef().apply {
            type = BodyType.STATIC
            position.set(0f, 0f)
        })

        var wallCount = 0
        for (nRect in blueprint.wallRects) {
            val wr = CoordinateMapper.nToWorldRect(nRect)
            if (wr.w <= 0f || wr.h <= 0f) continue
            addBoxFixture(wallBody, wr.cx, wr.cy, wr.w * 0.5f, wr.h * 0.5f, restitution)
            wallCount++
        }

        // Invisible left/right containment walls spanning y = [-20, WORLD_H + 20].
        val boundaryHalfH = (BOUNDARY_MAX_Y_M - BOUNDARY_MIN_Y_M) * 0.5f
        val boundaryCenterY = (BOUNDARY_MAX_Y_M + BOUNDARY_MIN_Y_M) * 0.5f
        addBoxFixture(wallBody, -BOUNDARY_THICKNESS_M * 0.5f, boundaryCenterY, BOUNDARY_THICKNESS_M * 0.5f, boundaryHalfH, 0f)
        addBoxFixture(
            wallBody,
            Config.WORLD_W_M + BOUNDARY_THICKNESS_M * 0.5f,
            boundaryCenterY,
            BOUNDARY_THICKNESS_M * 0.5f,
            boundaryHalfH,
            0f,
        )

        val spawn = CoordinateMapper.nToWorld(blueprint.hero.x, blueprint.hero.y)
        val heroRadius = Config.HERO_RADIUS_M * heroScale
        val heroBody = world.createBody(BodyDef().apply {
            type = BodyType.DYNAMIC
            position.set(spawn.x, spawn.y)
            fixedRotation = true
            bullet = true
        })
        heroBody.createFixture(createHeroFixtureDef(heroRadius))
        heroBody.setAwake(true)

        return BuiltWorld(
            world = world,
            wallBody = wallBody,
            heroBody = heroBody,
            wallRectCount = wallCount,
            heroRadius = heroRadius,
        )
    }

    private fun addBoxFixture(
        body: Body,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        restitution: Float,
    ) {
        val shape = PolygonShape().apply {
            setAsBox(halfW, halfH, Vec2(cx, cy), 0f)
        }
        body.createFixture(FixtureDef().apply {
            this.shape = shape
            friction = 0.2f
            this.restitution = restitution
            isSensor = false
        })
    }
}

internal fun createHeroFixtureDef(radius: Float): FixtureDef {
    val shape = CircleShape().apply { m_radius = radius }
    return FixtureDef().apply {
        this.shape = shape
        density = 1f
        friction = 0.1f
        restitution = 0f
        isSensor = false
    }
}
