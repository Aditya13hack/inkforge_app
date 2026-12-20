package com.chanakya4code.inkforge.domain

import kotlinx.serialization.Serializable

/** Playable object categories derived by CV colour rules, on-device AI, or user edits. */
@Serializable
enum class ObjectType {
    WALL,
    SPRING,
    SPIKE,
    LAVA,
    COIN,
    GOAL,
    HERO,
    ENEMY,
    ICE_PAD,
    FAN_UP,
}

/** Rule modifiers recognized in the top RULES strip or toggled on Review. */
@Serializable
enum class Rule {
    MOON_GRAVITY,
    HEAVY_GRAVITY,
    ICE_FLOOR,
    STICKY_FLOOR,
    BOUNCY,
    DOUBLE_SPEED,
    TINY_HERO,
    GIANT_HERO,
}

/** Optional hero ability inferred from the hero doodle or picked on Review. */
@Serializable
enum class HeroPower {
    NONE,
    DOUBLE_JUMP,
    DASH,
    LOW_GRAVITY_GLIDE,
}

/** Visual rendering theme. */
@Serializable
enum class Theme {
    PAPER_DAY,
    NEON_NIGHT,
}

/** Ground friction / acceleration profile. */
@Serializable
enum class Surface {
    NORMAL,
    ICE,
    STICKY,
}

/** Provenance of an object label shown on the Review screen. */
@Serializable
enum class LabelSource {
    AI,
    COLOR,
    USER,
    DEFAULT,
}
