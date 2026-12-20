package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.domain.Rule

/**
 * Pure-Kotlin RULES strip keyword matcher and conflict resolver (Part D4).
 */
object RuleKeywordMapper {
    private val keywordTable: List<Pair<List<String>, Rule>> = listOf(
        listOf("MOON", "SPACE", "LOWGRAV") to Rule.MOON_GRAVITY,
        listOf("HEAVY", "JUPITER") to Rule.HEAVY_GRAVITY,
        listOf("ICE", "SLIP") to Rule.ICE_FLOOR,
        listOf("STICKY", "MUD", "GLUE") to Rule.STICKY_FLOOR,
        listOf("BOUNCE", "BOUNCY", "RUBBER") to Rule.BOUNCY,
        listOf("2X", "FAST", "TURBO", "SPEED") to Rule.DOUBLE_SPEED,
        listOf("TINY", "MINI", "SMALL") to Rule.TINY_HERO,
        listOf("GIANT", "BIG", "HUGE") to Rule.GIANT_HERO,
    )

    private val conflictPairs: List<Pair<Rule, Rule>> = listOf(
        Rule.MOON_GRAVITY to Rule.HEAVY_GRAVITY,
        Rule.ICE_FLOOR to Rule.STICKY_FLOOR,
        Rule.TINY_HERO to Rule.GIANT_HERO,
    )

    /** Normalises raw OCR text (uppercase, strip spaces/punctuation except digits) and extracts rules left-to-right. */
    fun map(rawText: String): RuleMappingResult {
        val normalized = normalize(rawText)
        if (normalized.isEmpty()) return RuleMappingResult(emptyList(), emptyList())

        val matches = mutableListOf<Pair<Int, Rule>>()
        for ((keywords, rule) in keywordTable) {
            var earliest = Int.MAX_VALUE
            for (kw in keywords) {
                val idx = normalized.indexOf(kw)
                if (idx in 0 until earliest) earliest = idx
            }
            if (earliest != Int.MAX_VALUE) {
                matches.add(earliest to rule)
            }
        }

        val ordered = matches.sortedBy { it.first }.map { it.second }
        return resolveConflicts(ordered)
    }

    /** Deduplicates [rules] in first-seen order and drops the second rule of any conflicting pair. */
    fun resolveConflicts(rules: List<Rule>): RuleMappingResult {
        val unique = rules.distinct()
        val kept = mutableListOf<Rule>()
        val conflicts = mutableListOf<Pair<Rule, Rule>>()

        for (rule in unique) {
            val opposing = conflictPairs.firstOrNull { (a, b) ->
                (a == rule && kept.contains(b)) || (b == rule && kept.contains(a))
            }
            if (opposing != null) {
                val winner = if (kept.contains(opposing.first)) opposing.first else opposing.second
                conflicts.add(winner to rule)
            } else {
                kept.add(rule)
            }
        }
        return RuleMappingResult(kept, conflicts)
    }

    /** Uppercases text and removes spaces and punctuation except ASCII letters and digits. */
    fun normalize(raw: String): String =
        raw.uppercase().filter { (it in 'A'..'Z') || (it in '0'..'9') }
}
