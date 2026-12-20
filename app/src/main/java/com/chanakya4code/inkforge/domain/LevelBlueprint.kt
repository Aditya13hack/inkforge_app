package com.chanakya4code.inkforge.domain

import com.chanakya4code.inkforge.core.Config
import kotlinx.serialization.Serializable

/** Normalized rectangle in canvas space (0..1, y DOWN, centre + size). */
@Serializable
data class NRect(
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
)

/** Non-wall, non-hero playable object placed by CV colour rules, AI labels, or user edits. */
@Serializable
data class LevelObject(
    val id: Int,
    val type: ObjectType,
    val rect: NRect,
    val confidence: Float = 1f,
    val source: LabelSource,
)

/** Hero spawn point (normalized centre), power, and optional sprite filename. */
@Serializable
data class HeroSpec(
    val x: Float,
    val y: Float,
    val power: HeroPower = HeroPower.NONE,
    val spriteFile: String? = null,
)

/** Engine physics parameters derived from active rules (clamped in LevelBuilder / WorldBuilder). */
@Serializable
data class PhysicsSpec(
    val gravityY: Float = Config.GRAVITY_DEFAULT,
    val speedMultiplier: Float = 1f,
    val restitution: Float = 0f,
    val surface: Surface = Surface.NORMAL,
    val heroScale: Float = 1f,
)

/** Measured pipeline statistics attached to a compiled blueprint. */
@Serializable
data class CompileStats(
    val inkRatio: Float,
    val blobCount: Int,
    val candidateCount: Int,
    val wallRectCount: Int,
    val cvMs: Long,
    val aiMs: Long?,
    val aiUsed: Boolean,
    val rulesSource: String,
)

/** Internal engine-built level blueprint (schemaVersion = 2, camelCase JSON). */
@Serializable
data class LevelBlueprint(
    val schemaVersion: Int = 2,
    val id: String,
    val createdAtMs: Long,
    val missionTitle: String,
    val missionIntro: String,
    val theme: Theme,
    val physics: PhysicsSpec,
    val hero: HeroSpec,
    val goal: NRect?,
    val objects: List<LevelObject>,
    val wallRects: List<NRect>,
    val rules: List<Rule>,
    val stats: CompileStats,
)
