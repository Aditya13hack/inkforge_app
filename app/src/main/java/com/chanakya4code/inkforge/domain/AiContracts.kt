package com.chanakya4code.inkforge.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Single label entry returned by the on-device vision model (no coordinates). */
@Serializable
data class AiLabel(
    val id: Int,
    val type: String,
    val confidence: Float? = null,
)

/** Strict AI-facing JSON contract for set-of-mark sketch reading (snake_case). */
@Serializable
data class AiSketchReading(
    val objects: List<AiLabel> = emptyList(),
    val rules: List<String> = emptyList(),
    @SerialName("hero_power") val heroPower: String? = null,
    val theme: String? = null,
)

/** Flat tool-call entry returned by the on-device model for voice commands. */
@Serializable
data class RawToolCall(
    val tool: String,
    val preset: String? = null,
    val surface: String? = null,
    val count: Int? = null,
    val speed: String? = null,
    val size: String? = null,
    val theme: String? = null,
    val multiplier: String? = null,
)

/** Strict AI-facing JSON contract for voice commands. */
@Serializable
data class RawVoiceCommand(
    val calls: List<RawToolCall> = emptyList(),
)

/** Sanitised title/intro returned by the mission composer or template fallback. */
@Serializable
data class MissionText(
    val title: String,
    val intro: String,
)

/** Deterministic summary passed into MissionComposer (LLM or template). */
data class LevelFacts(
    val theme: Theme,
    val rules: List<Rule>,
    val coins: Int,
    val enemies: Int,
    val hazards: Int,
    val heroPower: HeroPower,
)
