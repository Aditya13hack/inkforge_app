package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.game.GameCommand
import kotlin.system.measureTimeMillis

/** Outcome of turning a voice/typed transcript into validated [GameCommand]s (Part I7). */
data class VoiceDirectiveResult(
    val transcript: String,
    val commands: List<GameCommand>,
    val usedAi: Boolean,
    val elapsedMs: Long,
    val hudSummary: String,
)

/**
 * Orchestrates voice commands: (1) local reset pre-pass -> (2) AI parseVoice (6 s) if ready ->
 * (3) deterministic [VoiceKeywordParser] fallback -> strict tool validation (Part H6 / I7).
 */
object VoiceDirector {
    suspend fun handleTranscript(
        transcript: String,
        aiStatus: AiStatus,
        compiler: SketchAiCompiler,
    ): VoiceDirectiveResult {
        val clean = transcript.trim()
        if (clean.isEmpty()) {
            return VoiceDirectiveResult(clean, emptyList(), false, 0L, "I didn't catch that")
        }

        // 1. Local reset pre-pass (no AI call).
        if (VoiceKeywordParser.isResetCommand(clean)) {
            val cmds = listOf(GameCommand.ResetToBlueprint)
            return VoiceDirectiveResult(
                transcript = clean,
                commands = cmds,
                usedAi = false,
                elapsedMs = 0L,
                hudSummary = formatSummary(clean, cmds, 0L),
            )
        }

        val aiReady = aiStatus == AiStatus.READY_GPU || aiStatus == AiStatus.READY_CPU
        var usedAi = false
        var commands: List<GameCommand> = emptyList()
        val elapsedMs = measureTimeMillis {
            if (aiReady) {
                when (val aiRes = compiler.parseVoice(clean)) {
                    is AiResult.Ok -> {
                        commands = AiJsonParser.validateVoiceCommands(aiRes.value)
                        usedAi = true
                    }
                    is AiResult.Fail -> {
                        commands = VoiceKeywordParser.parseCommands(clean)
                    }
                }
            } else {
                commands = VoiceKeywordParser.parseCommands(clean)
            }
        }

        val summary = formatSummary(clean, commands, elapsedMs)
        return VoiceDirectiveResult(clean, commands, usedAi, elapsedMs, summary)
    }

    /** Formats HUD caption matching Part I7: `Heard: "…" • Applied: set_gravity(MOON) • 1.4 s`. */
    fun formatSummary(transcript: String, commands: List<GameCommand>, elapsedMs: Long): String {
        if (commands.isEmpty()) {
            return "Heard: \"$transcript\" — I didn't catch that"
        }
        val applied = commands.joinToString(", ") { formatCommand(it) }
        val secText = "${"%.1f".format(elapsedMs / 1000.0)} s"
        return "Heard: \"$transcript\" • Applied: $applied • $secText"
    }

    fun formatCommand(cmd: GameCommand): String = when (cmd) {
        is GameCommand.SetGravity -> "set_gravity(${cmd.preset.name})"
        is GameCommand.SetSurface -> "set_surface(${cmd.surface.name})"
        is GameCommand.SpawnEnemies -> "spawn_enemies(${cmd.count}, ${cmd.speed.name})"
        is GameCommand.ScaleHero -> "scale_hero(${cmd.size.name})"
        is GameCommand.SetTheme -> "set_theme(${cmd.theme.name})"
        is GameCommand.SetSpeed -> "set_speed(${cmd.preset.name})"
        GameCommand.ResetToBlueprint -> "reset_to_blueprint()"
    }
}
