package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.AiLabel
import com.chanakya4code.inkforge.domain.AiSketchReading
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.RawToolCall
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.EnemySpeed
import com.chanakya4code.inkforge.game.GameCommand
import com.chanakya4code.inkforge.game.GravityPreset
import com.chanakya4code.inkforge.game.HeroSize
import com.chanakya4code.inkforge.game.SpeedPreset
import com.chanakya4code.inkforge.vision.RuleKeywordMapper
import kotlinx.serialization.json.Json

/** Validated result of [AiJsonParser.parseAndValidateSketch]. */
data class ValidatedSketchReading(
    val labels: Map<Int, Pair<ObjectType, Float>>,
    val rules: List<Rule>,
    val ruleConflicts: List<Pair<Rule, Rule>>,
    val heroPower: HeroPower,
    val theme: Theme?,
    val multipleHeroes: Boolean,
    val multipleGoals: Boolean,
)

/**
 * Extracts, cleans, decodes, and strictly validates untrusted AI JSON outputs (Parts F2–F4, H5).
 */
object AiJsonParser {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val trailingCommaRegex = Regex(",\\s*([}\\]])")
    private val codeFenceRegex = Regex("```(?:json)?", RegexOption.IGNORE_CASE)

    /**
     * Strips markdown fences, finds the first balanced `{...}` respecting quoted strings/escapes,
     * and removes trailing commas. Returns `null` if no balanced JSON object exists.
     */
    fun extractJsonObject(raw: String): String? {
        if (raw.isBlank()) return null
        val cleaned = raw.replace(codeFenceRegex, "").trim()
        val start = cleaned.indexOf('{')
        if (start < 0) return null

        var depth = 0
        var inString = false
        var escape = false
        for (i in start until cleaned.length) {
            val ch = cleaned[i]
            if (inString) {
                if (escape) {
                    escape = false
                } else if (ch == '\\') {
                    escape = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            val slice = cleaned.substring(start, i + 1)
                            return slice.replace(trailingCommaRegex, "$1")
                        }
                    }
                }
            }
        }
        return null
    }

    /** Decodes raw model text into [AiSketchReading], returning null on malformed output. */
    fun decodeSketch(raw: String): AiSketchReading? {
        val objStr = extractJsonObject(raw) ?: return null
        return runCatching { lenientJson.decodeFromString<AiSketchReading>(objStr) }.getOrNull()
    }

    /** Decodes raw model text into [RawVoiceCommand], returning null on malformed output. */
    fun decodeVoice(raw: String): RawVoiceCommand? {
        val objStr = extractJsonObject(raw) ?: return null
        return runCatching { lenientJson.decodeFromString<RawVoiceCommand>(objStr) }.getOrNull()
    }

    /** Decodes and sanitises [MissionText] (Part F4: title <= 40 chars, intro <= 120 chars). */
    fun parseMission(raw: String): MissionText? {
        val objStr = extractJsonObject(raw) ?: return null
        val decoded = runCatching { lenientJson.decodeFromString<MissionText>(objStr) }.getOrNull() ?: return null
        val title = sanitizeLine(decoded.title, MAX_TITLE_CHARS)
        val intro = sanitizeLine(decoded.intro, MAX_INTRO_CHARS)
        if (title.isEmpty() || intro.isEmpty()) return null
        return MissionText(title = title, intro = intro)
    }

    /** Full F2 validation order on a decoded [AiSketchReading]. */
    fun validateSketch(reading: AiSketchReading, candidateIds: List<Int>): ValidatedSketchReading {
        val validIds = candidateIds.toSet()

        // 1. Keep only valid candidate ids; duplicates -> keep highest confidence.
        val dedupedById = LinkedHashMap<Int, AiLabel>()
        for (entry in reading.objects) {
            if (entry.id !in validIds) continue
            val conf = (entry.confidence ?: DEFAULT_CONFIDENCE).coerceIn(0f, 1f)
            val prev = dedupedById[entry.id]
            val prevConf = prev?.confidence ?: DEFAULT_CONFIDENCE
            if (prev == null || conf > prevConf) {
                dedupedById[entry.id] = entry.copy(confidence = conf)
            }
        }

        // 2 & 3. Safe enum parse; missing confidence = 0.6; clamp 0..1; < AI_CONFIDENCE_MIN -> WALL.
        val resolved = LinkedHashMap<Int, Pair<ObjectType, Float>>()
        for ((id, label) in dedupedById) {
            val conf = (label.confidence ?: DEFAULT_CONFIDENCE).coerceIn(0f, 1f)
            val parsedType = safeEnum<ObjectType>(label.type) ?: ObjectType.WALL
            val finalType = if (conf < Config.AI_CONFIDENCE_MIN) ObjectType.WALL else parsedType
            resolved[id] = finalType to conf
        }

        // 4. At most 1 HERO and 1 GOAL (keep highest confidence; extras -> WALL + warning flag).
        val heroIds = resolved.entries.filter { it.value.first == ObjectType.HERO }
        val multipleHeroes = heroIds.size > 1
        if (multipleHeroes) {
            val winnerId = heroIds.maxByOrNull { it.value.second }?.key
            heroIds.filter { it.key != winnerId }.forEach { (id, pair) ->
                resolved[id] = ObjectType.WALL to pair.second
            }
        }
        val goalIds = resolved.entries.filter { it.value.first == ObjectType.GOAL }
        val multipleGoals = goalIds.size > 1
        if (multipleGoals) {
            val winnerId = goalIds.maxByOrNull { it.value.second }?.key
            goalIds.filter { it.key != winnerId }.forEach { (id, pair) ->
                resolved[id] = ObjectType.WALL to pair.second
            }
        }

        // 5. Rules: safe parse, drop unknown, dedupe, resolve conflicts.
        val parsedRules = reading.rules.mapNotNull { rawRule ->
            safeEnum<Rule>(rawRule) ?: RuleKeywordMapper.map(rawRule).rules.firstOrNull()
        }
        val ruleResult = RuleKeywordMapper.resolveConflicts(parsedRules)

        // 6. hero_power: safe parse, ignored if no HERO exists.
        val hasHero = resolved.values.any { it.first == ObjectType.HERO }
        val power = if (hasHero) {
            safeEnum<HeroPower>(reading.heroPower) ?: HeroPower.NONE
        } else {
            HeroPower.NONE
        }

        // 7. theme: safe parse, unknown -> null (caller/light sensor decides).
        val theme = safeEnum<Theme>(reading.theme)

        return ValidatedSketchReading(
            labels = resolved,
            rules = ruleResult.rules,
            ruleConflicts = ruleResult.conflictPairs,
            heroPower = power,
            theme = theme,
            multipleHeroes = multipleHeroes,
            multipleGoals = multipleGoals,
        )
    }

    /** Convenience: decode + validate sketch output in one step. */
    fun parseAndValidateSketch(raw: String, candidateIds: List<Int>): ValidatedSketchReading? {
        val decoded = decodeSketch(raw) ?: return null
        return validateSketch(decoded, candidateIds)
    }

    /** Strict F3 tool-call validation: drop unknown tools/invalid enums, clamp count 1..3, max 3 calls. */
    fun validateVoiceCommands(rawCommand: RawVoiceCommand): List<GameCommand> {
        val out = mutableListOf<GameCommand>()
        for (call in rawCommand.calls) {
            if (out.size >= MAX_VOICE_CALLS) break
            val mapped = mapToolCall(call) ?: continue
            out.add(mapped)
        }
        return out
    }

    private fun mapToolCall(call: RawToolCall): GameCommand? = when (normalizeKey(call.tool)) {
        "SET_GRAVITY" -> safeEnum<GravityPreset>(call.preset)?.let { GameCommand.SetGravity(it) }
        "SET_SURFACE" -> safeEnum<Surface>(call.surface)?.let { GameCommand.SetSurface(it) }
        "SPAWN_ENEMIES" -> {
            val speed = safeEnum<EnemySpeed>(call.speed) ?: EnemySpeed.NORMAL
            val count = (call.count ?: 1).coerceIn(1, 3)
            GameCommand.SpawnEnemies(count, speed)
        }
        "SCALE_HERO" -> safeEnum<HeroSize>(call.size)?.let { GameCommand.ScaleHero(it) }
        "SET_THEME" -> safeEnum<Theme>(call.theme)?.let { GameCommand.SetTheme(it) }
        "SET_SPEED" -> safeEnum<SpeedPreset>(call.multiplier)?.let { GameCommand.SetSpeed(it) }
        else -> null
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().uppercase().replace('-', '_').replace(Regex("\\s+"), "_")

    private fun sanitizeLine(raw: String, maxChars: Int): String =
        raw.replace(Regex("[\"'`\\r\\n]+"), " ")
            .replace(Regex("\\*+|#+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxChars)

    private inline fun <reified T : Enum<T>> safeEnum(raw: String?): T? {
        if (raw.isNullOrBlank()) return null
        val key = normalizeKey(raw)
        return enumValues<T>().firstOrNull { it.name == key }
    }

    const val DEFAULT_CONFIDENCE = 0.6f
    const val MAX_VOICE_CALLS = 3
    const val MAX_TITLE_CHARS = 40
    const val MAX_INTRO_CHARS = 120
}
