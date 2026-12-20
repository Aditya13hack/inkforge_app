package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LevelObject
import com.chanakya4code.inkforge.domain.ObjectType

/** Code-driven patrolling enemy actor (not a JBox2D body, Part I5). */
class EnemyActor(
    var x: Float,
    var y: Float,
    var dir: Int = 1,
    var speed: Float = Config.ENEMY_NORMAL,
    var alive: Boolean = true,
) {
    val halfSize: Float = Config.ENEMY_SIZE_M * 0.5f
}

/** Result of advancing enemies and testing contact with the hero. */
data class EnemyOutcome(
    val stompedPoints: List<Point2D> = emptyList(),
    val bounceVy: Float? = null,
    val hitHero: Boolean = false,
)

/**
 * Raycast-driven patrol enemy simulator and stomp-vs-side-hit resolver (Part I5).
 */
class EnemySystem {
    val enemies: MutableList<EnemyActor> = mutableListOf()

    /** Populates enemies from blueprint objects snapped down onto ground via [raycaster]. */
    fun loadFromBlueprint(objects: List<LevelObject>, raycaster: WallRaycaster) {
        enemies.clear()
        for (obj in objects) {
            if (obj.type != ObjectType.ENEMY) continue
            val wr = CoordinateMapper.nToWorldRect(obj.rect)
            val bottomY = wr.cy - wr.h * 0.5f
            val hit = raycaster.cast(wr.cx, bottomY + 0.6f, wr.cx, bottomY - 2.0f)
            val halfH = Config.ENEMY_SIZE_M * 0.5f
            val spawnY = if (hit != null) hit.y + halfH else bottomY + halfH
            enemies.add(EnemyActor(x = wr.cx, y = spawnY, dir = 1, speed = Config.ENEMY_NORMAL))
        }
    }

    /** Spawns up to [count] enemies around `heroX ± 5 m` snapped onto ground (skips spots with no ground). */
    fun spawnNearHero(
        heroX: Float,
        heroY: Float,
        count: Int,
        speed: EnemySpeed,
        raycaster: WallRaycaster,
    ) {
        val clampedCount = count.coerceIn(1, 3)
        val speedValue = when (speed) {
            EnemySpeed.SLOW -> Config.ENEMY_SLOW
            EnemySpeed.NORMAL -> Config.ENEMY_NORMAL
            EnemySpeed.FAST -> Config.ENEMY_FAST
        }
        val offsets = listOf(5f, -5f, 3.5f)
        val halfH = Config.ENEMY_SIZE_M * 0.5f
        for (i in 0 until clampedCount) {
            val targetX = (heroX + offsets[i % offsets.size]).coerceIn(0.6f, Config.WORLD_W_M - 0.6f)
            val hit = raycaster.cast(targetX, heroY + 1.5f, targetX, heroY - 5f) ?: continue
            enemies.add(
                EnemyActor(
                    x = targetX,
                    y = hit.y + halfH,
                    dir = if (targetX >= heroX) -1 else 1,
                    speed = speedValue,
                )
            )
        }
    }

    /** Scales all living enemy patrol speeds (used once by rule-based assist after 5 deaths). */
    fun scaleAllSpeeds(factor: Float) {
        for (enemy in enemies) {
            enemy.speed *= factor
        }
    }

    /** Steps patrol rays and checks hero contact (stomp vs side collision). */
    fun step(
        dt: Float,
        raycaster: WallRaycaster,
        heroX: Float,
        heroY: Float,
        heroRadius: Float,
        heroVy: Float,
        gravityMagnitude: Float,
        gravitySign: Int,
        invulnerable: Boolean,
    ): EnemyOutcome {
        val sign = if (gravitySign >= 0) 1 else -1
        val stomped = mutableListOf<Point2D>()
        var bounceVy: Float? = null
        var hitHero = false

        for (enemy in enemies) {
            if (!enemy.alive) continue

            // Ground snap ray.
            val groundHit = raycaster.cast(enemy.x, enemy.y + 0.6f, enemy.x, enemy.y - 1.4f)
            if (groundHit == null) {
                enemy.dir = -enemy.dir
            } else {
                val targetY = groundHit.y + enemy.halfSize
                enemy.y += (targetY - enemy.y) * 0.5f
            }

            // Forward wall check.
            val wallHit = raycaster.cast(enemy.x, enemy.y, enemy.x + enemy.dir * 0.5f, enemy.y)
            if (wallHit != null) {
                enemy.dir = -enemy.dir
            } else {
                // Ledge check ahead.
                val ledgeX = enemy.x + enemy.dir * 0.4f
                val ledgeHit = raycaster.cast(ledgeX, enemy.y, ledgeX, enemy.y - 1.0f)
                if (ledgeHit == null) {
                    enemy.dir = -enemy.dir
                }
            }

            enemy.x = (enemy.x + enemy.dir * enemy.speed * dt)
                .coerceIn(enemy.halfSize, Config.WORLD_W_M - enemy.halfSize)

            // Contact test against hero circle.
            val rect = WorldRect(enemy.x, enemy.y, enemy.halfSize * 2f, enemy.halfSize * 2f)
            if (TriggerSystem.circleIntersectsRect(heroX, heroY, heroRadius, rect)) {
                val falling = heroVy * sign < -1f
                val above = (heroY - enemy.y) * sign >= 0.15f
                if (falling && above) {
                    enemy.alive = false
                    stomped.add(Point2D(enemy.x, enemy.y))
                    bounceVy = sign * 0.8f * HeroController.computeJumpSpeed(gravityMagnitude)
                } else if (!invulnerable) {
                    hitHero = true
                }
            }
        }

        return EnemyOutcome(stompedPoints = stomped, bounceVy = bounceVy, hitHero = hitHero)
    }
}
