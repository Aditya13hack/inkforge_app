package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme

/** Gravity presets accepted by the Voice Director and engine command queue. */
enum class GravityPreset {
    MOON,
    EARTH,
    HEAVY,
    FLIP,
}

/** Enemy patrol speeds selectable via Voice Director or level authoring. */
enum class EnemySpeed {
    SLOW,
    NORMAL,
    FAST,
}

/** Hero radius presets accepted by ScaleHero command. */
enum class HeroSize {
    TINY,
    NORMAL,
    GIANT,
}

/** Run-speed multiplier presets accepted by SetSpeed command. */
enum class SpeedPreset {
    NORMAL,
    DOUBLE,
}

/**
 * Thread-safe commands sent into the game thread via ConcurrentLinkedQueue (Part E2 / I7).
 */
sealed interface GameCommand {
    data class SetGravity(val preset: GravityPreset) : GameCommand
    data class SetSurface(val surface: Surface) : GameCommand
    data class SpawnEnemies(val count: Int, val speed: EnemySpeed) : GameCommand
    data class ScaleHero(val size: HeroSize) : GameCommand
    data class SetTheme(val theme: Theme) : GameCommand
    data class SetSpeed(val preset: SpeedPreset) : GameCommand
    data object ResetToBlueprint : GameCommand
}
