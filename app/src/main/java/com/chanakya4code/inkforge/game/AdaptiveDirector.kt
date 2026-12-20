package com.chanakya4code.inkforge.game

import kotlin.math.hypot

/** Event emitted by [AdaptiveDirector] (always labelled rule-based, Part C10 / I8). */
sealed interface DirectorReaction {
    data class AddCheckpoint(val x: Float, val y: Float, val caption: String) : DirectorReaction
    data class AssistEnemies(val speedFactor: Float, val caption: String) : DirectorReaction
}

/**
 * Rule-based Adaptive Director (no ML, no persistence, Part I8).
 * - Samples grounded hero positions every 0.5 s into a 16-entry ring buffer.
 * - After >= 2 deaths within 1.5 m with no checkpoint within 3 m before that spot,
 *   places a checkpoint at the oldest grounded sample >= 2 m from the death cluster (never behind spawn).
 * - After 5 total deaths, slows enemies by 0.8x once.
 */
class AdaptiveDirector(
    private val spawnX: Float,
) {
    private val groundedSamples = ArrayDeque<Point2D>(MAX_SAMPLES)
    private val deathPoints = mutableListOf<Point2D>()
    private var sampleTimer = 0f
    private var totalDeaths = 0
    private var assistTriggered = false

    /** Records a grounded position sample every 0.5 s while the hero is standing on solid ground. */
    fun updateGroundedSample(dt: Float, grounded: Boolean, x: Float, y: Float) {
        if (!grounded) return
        sampleTimer += dt
        if (sampleTimer >= SAMPLE_INTERVAL_S) {
            sampleTimer = 0f
            if (groundedSamples.size >= MAX_SAMPLES) {
                groundedSamples.removeFirst()
            }
            groundedSamples.addLast(Point2D(x, y))
        }
    }

    /** Convenience for deterministic tests injecting samples directly. */
    fun recordSampleDirect(x: Float, y: Float) {
        if (groundedSamples.size >= MAX_SAMPLES) {
            groundedSamples.removeFirst()
        }
        groundedSamples.addLast(Point2D(x, y))
    }

    /** Evaluates death clustering and 5-death assist rules. */
    fun onDeath(x: Float, y: Float, existingCheckpoints: List<RuntimeCheckpoint>): List<DirectorReaction> {
        totalDeaths++
        val point = Point2D(x, y)
        deathPoints.add(point)
        val reactions = mutableListOf<DirectorReaction>()

        // Check >= 2 deaths within 1.5 m cluster.
        val clusterCount = deathPoints.count { hypot(it.x - x, it.y - y) <= CLUSTER_RADIUS_M }
        if (clusterCount >= CLUSTER_DEATH_THRESHOLD) {
            val hasNearbyBefore = existingCheckpoints.any { cp ->
                cp.x <= x && (x - cp.x) <= CHECKPOINT_DEDUPE_M
            }
            if (!hasNearbyBefore) {
                val chosen = groundedSamples.firstOrNull { sample ->
                    sample.x >= spawnX && hypot(sample.x - x, sample.y - y) >= MIN_SAFE_DIST_M
                }
                if (chosen != null) {
                    reactions.add(
                        DirectorReaction.AddCheckpoint(
                            x = chosen.x,
                            y = chosen.y,
                            caption = "Director (rule-based): checkpoint added before the spot you keep falling.",
                        )
                    )
                }
            }
        }

        // After 5 total deaths: enemy speed x0.8 once.
        if (totalDeaths >= ASSIST_DEATH_THRESHOLD && !assistTriggered) {
            assistTriggered = true
            reactions.add(
                DirectorReaction.AssistEnemies(
                    speedFactor = ASSIST_SPEED_FACTOR,
                    caption = "Director (rule-based): assist on.",
                )
            )
        }

        return reactions
    }

    fun reset() {
        groundedSamples.clear()
        deathPoints.clear()
        sampleTimer = 0f
        totalDeaths = 0
        assistTriggered = false
    }

    fun lastGroundedSample(): Point2D? = groundedSamples.lastOrNull()

    companion object {
        const val SAMPLE_INTERVAL_S = 0.5f
        const val MAX_SAMPLES = 16
        const val CLUSTER_RADIUS_M = 1.5f
        const val CLUSTER_DEATH_THRESHOLD = 2
        const val CHECKPOINT_DEDUPE_M = 3.0f
        const val MIN_SAFE_DIST_M = 2.0f
        const val ASSIST_DEATH_THRESHOLD = 5
        const val ASSIST_SPEED_FACTOR = 0.8f
    }
}
