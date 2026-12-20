package com.chanakya4code.inkforge.domain

/** Top-level gameplay state machine phases (Part I6). */
enum class GamePhase {
    PLAYING,
    DYING,
    WON,
    PAUSED,
}

/** Immutable throttled snapshot published from the game thread to Compose UI (<= 10 Hz). */
data class GameSnapshot(
    val phase: GamePhase = GamePhase.PLAYING,
    val levelTitle: String = "",
    val coinsCollected: Int = 0,
    val coinsTotal: Int = 0,
    val deaths: Int = 0,
    val elapsedSec: Float = 0f,
    val gravityMagnitude: Float = 14f,
    val gravitySign: Int = 1,
    val surface: Surface = Surface.NORMAL,
    val speedMultiplier: Float = 1f,
    val heroScale: Float = 1f,
    val theme: Theme = Theme.PAPER_DAY,
    val fps: Float = 0f,
    val worstFrameMs: Float = 0f,
    val refreshRateHz: Float = 0f,
    val maxRefreshRateHz: Float = 0f,
    val caption: String? = null,
    val renderError: String? = null,
)
