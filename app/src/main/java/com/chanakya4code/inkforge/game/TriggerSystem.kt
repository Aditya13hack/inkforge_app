package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.LevelObject
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import kotlin.math.hypot
import kotlin.math.max

/** Active runtime object in world coordinates managed outside JBox2D. */
class RuntimeObject(
    val id: Int,
    val type: ObjectType,
    val rect: WorldRect,
    var collected: Boolean = false,
    var springCooldown: Float = 0f,
    var springAnimTimer: Float = 0f,
)

/** Active rule-based checkpoint spawned by AdaptiveDirector (Part I8). */
data class RuntimeCheckpoint(
    val x: Float,
    val y: Float,
    var activated: Boolean = false,
)

/** Events produced by one [TriggerSystem.step] evaluation. */
data class TriggerOutcome(
    val coinsCollected: List<Point2D> = emptyList(),
    val hitHazard: Boolean = false,
    val bouncedSpring: Boolean = false,
    val newVy: Float? = null,
    val reachedGoal: Boolean = false,
    val onIcePad: Boolean = false,
    val activatedCheckpoint: RuntimeCheckpoint? = null,
)

/**
 * Pure circle-vs-rect overlap trigger engine for coins, hazards, springs, goal, zones, and checkpoints (Part I4).
 */
class TriggerSystem(
    objects: List<LevelObject>,
    goalRect: NRect?,
) {
    val runtimeObjects: MutableList<RuntimeObject> = objects
        .filter { it.type != ObjectType.WALL && it.type != ObjectType.HERO && it.type != ObjectType.ENEMY }
        .map { obj ->
            RuntimeObject(
                id = obj.id,
                type = obj.type,
                rect = CoordinateMapper.nToWorldRect(obj.rect),
            )
        }
        .toMutableList()

    val goalWorldRect: WorldRect? = goalRect?.let { CoordinateMapper.nToWorldRect(it) }
    val checkpoints: MutableList<RuntimeCheckpoint> = mutableListOf()

    /** Evaluates all non-enemy overlaps after `world.step`. */
    fun step(
        dt: Float,
        heroX: Float,
        heroY: Float,
        heroRadius: Float,
        heroVy: Float,
        gravityMagnitude: Float,
        gravitySign: Int,
        invulnerable: Boolean,
    ): TriggerOutcome {
        val sign = if (gravitySign >= 0) 1 else -1
        val collectedPoints = mutableListOf<Point2D>()
        var hitHazard = false
        var bouncedSpring = false
        var updatedVy = heroVy
        var vyChanged = false
        var onIcePad = false
        var reachedGoal = false
        var activatedCp: RuntimeCheckpoint? = null

        for (obj in runtimeObjects) {
            if (obj.springCooldown > 0f) obj.springCooldown = max(0f, obj.springCooldown - dt)
            if (obj.springAnimTimer > 0f) obj.springAnimTimer = max(0f, obj.springAnimTimer - dt)

            when (obj.type) {
                ObjectType.COIN -> if (!obj.collected && circleIntersectsRect(heroX, heroY, heroRadius, obj.rect)) {
                    obj.collected = true
                    collectedPoints.add(Point2D(obj.rect.cx, obj.rect.cy))
                }
                ObjectType.LAVA, ObjectType.SPIKE -> if (!invulnerable) {
                    val shrunk = shrinkRect(obj.rect, Config.HAZARD_SHRINK)
                    if (circleIntersectsRect(heroX, heroY, heroRadius, shrunk)) {
                        hitHazard = true
                    }
                }
                ObjectType.SPRING -> {
                    val falling = updatedVy * sign < 0.5f
                    val aboveCenter = (heroY - obj.rect.cy) * sign > 0f
                    if (obj.springCooldown <= 0f && falling && aboveCenter &&
                        circleIntersectsRect(heroX, heroY, heroRadius, obj.rect)
                    ) {
                        updatedVy = sign * HeroController.computeSpringSpeed(gravityMagnitude)
                        vyChanged = true
                        bouncedSpring = true
                        obj.springCooldown = SPRING_COOLDOWN_S
                        obj.springAnimTimer = SPRING_ANIM_S
                    }
                }
                ObjectType.FAN_UP -> if (circleIntersectsRect(heroX, heroY, heroRadius, obj.rect)) {
                    updatedVy += sign * Config.FAN_ACCEL * dt
                    vyChanged = true
                }
                ObjectType.ICE_PAD -> {
                    val expanded = WorldRect(
                        cx = obj.rect.cx,
                        cy = obj.rect.cy + sign * 0.15f,
                        w = obj.rect.w,
                        h = obj.rect.h + 0.3f,
                    )
                    if (circleIntersectsRect(heroX, heroY, heroRadius, expanded)) {
                        onIcePad = true
                    }
                }
                ObjectType.WALL, ObjectType.HERO, ObjectType.ENEMY, ObjectType.GOAL -> Unit
            }
        }

        // Goal check: explicit blueprint goal rect or any GOAL object, expanded 20%.
        val goalCandidates = buildList {
            goalWorldRect?.let { add(it) }
            runtimeObjects.filter { it.type == ObjectType.GOAL }.forEach { add(it.rect) }
        }
        for (gRect in goalCandidates) {
            val expanded = WorldRect(gRect.cx, gRect.cy, gRect.w * 1.2f, gRect.h * 1.2f)
            if (circleIntersectsRect(heroX, heroY, heroRadius, expanded)) {
                reachedGoal = true
                break
            }
        }

        // Rule-based Director checkpoints (within 0.6 m).
        for (cp in checkpoints) {
            if (!cp.activated && hypot(heroX - cp.x, heroY - cp.y) <= CHECKPOINT_RADIUS_M) {
                cp.activated = true
                activatedCp = cp
            }
        }

        return TriggerOutcome(
            coinsCollected = collectedPoints,
            hitHazard = hitHazard,
            bouncedSpring = bouncedSpring,
            newVy = if (vyChanged) updatedVy else null,
            reachedGoal = reachedGoal,
            onIcePad = onIcePad,
            activatedCheckpoint = activatedCp,
        )
    }

    /** Restores collected state if restarting the same level fresh. */
    fun resetAll() {
        for (obj in runtimeObjects) {
            obj.collected = false
            obj.springCooldown = 0f
            obj.springAnimTimer = 0f
        }
        checkpoints.clear()
    }

    companion object {
        const val SPRING_COOLDOWN_S = 0.15f
        const val SPRING_ANIM_S = 0.15f
        const val CHECKPOINT_RADIUS_M = 0.6f

        /** Pure circle vs centre-sized AABB intersection test in world meters. */
        fun circleIntersectsRect(cx: Float, cy: Float, r: Float, rect: WorldRect): Boolean {
            val halfW = rect.w * 0.5f
            val halfH = rect.h * 0.5f
            val nearestX = cx.coerceIn(rect.cx - halfW, rect.cx + halfW)
            val nearestY = cy.coerceIn(rect.cy - halfH, rect.cy + halfH)
            val dx = cx - nearestX
            val dy = cy - nearestY
            return (dx * dx + dy * dy) <= r * r
        }

        /** Shrinks a rectangle by [fraction] on every side (Part I4 hazard fairness). */
        fun shrinkRect(rect: WorldRect, fraction: Float): WorldRect {
            val keep = (1f - 2f * fraction).coerceAtLeast(0.05f)
            return WorldRect(
                cx = rect.cx,
                cy = rect.cy,
                w = (rect.w * keep).coerceAtLeast(0.02f),
                h = (rect.h * keep).coerceAtLeast(0.02f),
            )
        }
    }
}
