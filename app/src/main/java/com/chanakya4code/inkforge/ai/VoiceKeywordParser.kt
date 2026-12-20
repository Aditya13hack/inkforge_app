package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.domain.RawToolCall
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import com.chanakya4code.inkforge.game.GameCommand

/**
 * Deterministic voice-command parser and reset pre-pass (Part H6 / I7).
 */
object VoiceKeywordParser {
    private val resetPhrases = listOf("back to normal", "reset", "undo", "normal mode", "default")

    /** True if the transcript is a local reset command (handled without calling the LLM). */
    fun isResetCommand(transcript: String): Boolean {
        val norm = transcript.trim().lowercase()
        if (norm.isEmpty()) return false
        if (norm == "normal") return true
        return resetPhrases.any { norm.contains(it) }
    }

    /** Parses spoken/typed text into up to 3 validated [RawToolCall]s using Part I7 keywords. */
    fun parseToRaw(transcript: String): RawVoiceCommand {
        val text = transcript.trim().lowercase()
        if (text.isEmpty()) return RawVoiceCommand(emptyList())

        val matches = mutableListOf<Pair<Int, RawToolCall>>()

        firstIndex(text, "moon", "low gravity", "space")?.let {
            matches.add(it to RawToolCall(tool = "set_gravity", preset = "MOON"))
        } ?: firstIndex(text, "heavy", "high gravity", "jupiter")?.let {
            matches.add(it to RawToolCall(tool = "set_gravity", preset = "HEAVY"))
        } ?: firstIndex(text, "flip", "invert", "upside")?.let {
            matches.add(it to RawToolCall(tool = "set_gravity", preset = "FLIP"))
        } ?: firstIndex(text, "earth gravity", "normal gravity")?.let {
            matches.add(it to RawToolCall(tool = "set_gravity", preset = "EARTH"))
        }

        firstIndex(text, "ice", "icy", "slip")?.let {
            matches.add(it to RawToolCall(tool = "set_surface", surface = "ICE"))
        } ?: firstIndex(text, "sticky", "mud", "glue")?.let {
            matches.add(it to RawToolCall(tool = "set_surface", surface = "STICKY"))
        }

        firstIndex(text, "enem", "monster", "chaser", "zombie")?.let { idx ->
            val count = when {
                containsAny(text, "three", "3") -> 3
                containsAny(text, "two", "2") -> 2
                else -> 1
            }
            val speed = when {
                containsAny(text, "fast", "quick") -> "FAST"
                containsAny(text, "slow") -> "SLOW"
                else -> "NORMAL"
            }
            matches.add(idx to RawToolCall(tool = "spawn_enemies", count = count, speed = speed))
        }

        firstIndex(text, "tiny", "small", "shrink", "mini")?.let {
            matches.add(it to RawToolCall(tool = "scale_hero", size = "TINY"))
        } ?: firstIndex(text, "giant", "big", "grow", "huge")?.let {
            matches.add(it to RawToolCall(tool = "scale_hero", size = "GIANT"))
        }

        firstIndex(text, "night", "neon", "dark")?.let {
            matches.add(it to RawToolCall(tool = "set_theme", theme = "NEON_NIGHT"))
        } ?: firstIndex(text, "day", "paper", "light mode")?.let {
            matches.add(it to RawToolCall(tool = "set_theme", theme = "PAPER_DAY"))
        }

        firstIndex(text, "double", "2x", "fast mode", "turbo")?.let {
            matches.add(it to RawToolCall(tool = "set_speed", multiplier = "DOUBLE"))
        }

        val ordered = matches.sortedBy { it.first }.map { it.second }
        return RawVoiceCommand(ordered.take(AiJsonParser.MAX_VOICE_CALLS))
    }

    /** Convenience returning validated engine commands (handles reset pre-pass locally). */
    fun parseCommands(transcript: String): List<GameCommand> {
        if (isResetCommand(transcript)) return listOf(GameCommand.ResetToBlueprint)
        return AiJsonParser.validateVoiceCommands(parseToRaw(transcript))
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { text.contains(it) }

    private fun firstIndex(text: String, vararg terms: String): Int? =
        terms.map { text.indexOf(it) }.filter { it >= 0 }.minOrNull()
}
