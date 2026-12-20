package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.domain.CompileStats
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.HeroSpec
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.LevelBlueprint
import com.chanakya4code.inkforge.domain.LevelObject
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.PhysicsSpec
import com.chanakya4code.inkforge.domain.Theme

/**
 * Hard-coded demo blueprints used in Phase 1 before the vision pipeline lands.
 */
object SampleLevels {
    /** Converts world-meter rectangle (left x, bottom y, width, height) into normalized NRect. */
    private fun rect(x: Float, yBottom: Float, w: Float, h: Float): NRect =
        CoordinateMapper.worldToNRect(WorldRect(x + w * 0.5f, yBottom + h * 0.5f, w, h))

    /** Generates a smooth ramp made of many small rectangles from (x0, topY0) to (x1, topY1). */
    private fun ramp(x0: Float, x1: Float, topY0: Float, topY1: Float, baseY: Float, steps: Int): List<NRect> {
        val stepW = (x1 - x0) / steps
        return (0 until steps).map { i ->
            val f = (i + 0.5f) / steps
            val topY = topY0 + (topY1 - topY0) * f
            rect(x0 + i * stepW, baseY, stepW + 0.01f, (topY - baseY).coerceAtLeast(0.1f))
        }
    }

    /** Level 1: flat ground, ramp, lava pit, spring, coins, goal. */
    fun demoLevel1(): LevelBlueprint {
        val walls = buildList {
            add(rect(0f, 0f, 5.2f, 1.0f))
            addAll(ramp(5.2f, 8.2f, 1.0f, 2.2f, 0f, steps = 16))
            add(rect(8.2f, 0f, 0.4f, 2.2f))
            add(rect(10.6f, 0f, 5.4f, 1.0f))
        }
        val objects = listOf(
            LevelObject(1, ObjectType.SPRING, rect(3.9f, 1.0f, 0.7f, 0.35f), 1f, LabelSource.DEFAULT),
            LevelObject(2, ObjectType.LAVA, rect(8.6f, 0f, 2.0f, 0.55f), 1f, LabelSource.DEFAULT),
            LevelObject(3, ObjectType.COIN, rect(2.5f, 1.55f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(4, ObjectType.COIN, rect(4.25f, 3.0f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(5, ObjectType.COIN, rect(6.8f, 2.4f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(6, ObjectType.COIN, rect(9.5f, 2.75f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(7, ObjectType.COIN, rect(12.2f, 1.65f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
        )
        val spawn = CoordinateMapper.worldToN(1.4f, 1.55f)
        return LevelBlueprint(
            id = "demo-level-1",
            createdAtMs = 0L,
            missionTitle = "Demo Sketch 1: Ink Ramp Run",
            missionIntro = "Demo level. Tilt to run, tap to jump, bounce the spring, and reach the flag.",
            theme = Theme.PAPER_DAY,
            physics = PhysicsSpec(),
            hero = HeroSpec(spawn.x, spawn.y, power = HeroPower.DOUBLE_JUMP),
            goal = rect(14.3f, 1.0f, 0.85f, 1.3f),
            objects = objects,
            wallRects = walls,
            rules = emptyList(),
            stats = CompileStats(0f, 0, 0, walls.size, 0L, null, false, "none"),
        )
    }

    /** Level 2: adds ice pad, lava pit, patrolling enemy, spikes, spring, and elevated goal. */
    fun demoLevel2(): LevelBlueprint {
        val walls = buildList {
            add(rect(0f, 0f, 4.5f, 1.0f))
            add(rect(6.0f, 0f, 5.2f, 1.2f))
            add(rect(11.2f, 0f, 4.8f, 1.0f))
            add(rect(13.0f, 2.6f, 3.0f, 0.5f))
        }
        val objects = listOf(
            LevelObject(1, ObjectType.ICE_PAD, rect(1.9f, 1.0f, 2.1f, 0.18f), 1f, LabelSource.DEFAULT),
            LevelObject(2, ObjectType.LAVA, rect(4.5f, 0f, 1.5f, 0.5f), 1f, LabelSource.DEFAULT),
            LevelObject(3, ObjectType.ENEMY, rect(7.6f, 1.2f, 0.6f, 0.6f), 1f, LabelSource.DEFAULT),
            LevelObject(4, ObjectType.SPIKE, rect(9.5f, 1.2f, 1.0f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(5, ObjectType.SPRING, rect(11.6f, 1.0f, 0.75f, 0.38f), 1f, LabelSource.DEFAULT),
            LevelObject(6, ObjectType.COIN, rect(5.25f, 2.1f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(7, ObjectType.COIN, rect(8.2f, 2.5f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
            LevelObject(8, ObjectType.COIN, rect(12.2f, 3.6f, 0.45f, 0.45f), 1f, LabelSource.DEFAULT),
        )
        val spawn = CoordinateMapper.worldToN(1.1f, 1.55f)
        return LevelBlueprint(
            id = "demo-level-2",
            createdAtMs = 0L,
            missionTitle = "Demo Sketch 2: Frost & Fangs",
            missionIntro = "Demo level with ice, spikes, and a patrolling enemy. Stomp from above!",
            theme = Theme.NEON_NIGHT,
            physics = PhysicsSpec(),
            hero = HeroSpec(spawn.x, spawn.y, power = HeroPower.DOUBLE_JUMP),
            goal = rect(14.5f, 3.1f, 0.85f, 1.3f),
            objects = objects,
            wallRects = walls,
            rules = emptyList(),
            stats = CompileStats(0f, 0, 0, walls.size, 0L, null, false, "none"),
        )
    }
}
