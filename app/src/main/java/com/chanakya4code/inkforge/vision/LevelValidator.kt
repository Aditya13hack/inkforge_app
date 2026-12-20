package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.IssueSeverity
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.ValidationIssue

/**
 * Deterministic level validator implementing the exact Part F5 issue table.
 * PLAY is enabled iff no issue has [IssueSeverity.ERROR].
 */
object LevelValidator {
    fun validate(
        inkRatio: Float,
        exceededMaxWallRects: Boolean,
        noGround: Boolean,
        spawnBlocked: Boolean,
        hasGoal: Boolean,
        goalBlocked: Boolean,
        multipleHeroes: Boolean,
        multipleGoals: Boolean,
        ruleConflicts: List<Pair<Rule, Rule>>,
        aiUnavailable: Boolean,
        noHeroDoodle: Boolean,
    ): List<ValidationIssue> = buildList {
        if (inkRatio < Config.INK_MIN_RATIO) {
            add(
                ValidationIssue(
                    code = "E_NO_INK",
                    severity = IssueSeverity.ERROR,
                    message = "No drawing found — use a dark pen and better light.",
                )
            )
        }
        if (inkRatio > Config.INK_MAX_RATIO || exceededMaxWallRects) {
            add(
                ValidationIssue(
                    code = "E_TOO_MUCH_INK",
                    severity = IssueSeverity.ERROR,
                    message = "Too much ink — is the paper filling the frame?",
                )
            )
        }
        if (noGround) {
            add(
                ValidationIssue(
                    code = "E_NO_GROUND",
                    severity = IssueSeverity.ERROR,
                    message = "No ground found under spawn — draw a floor line and rescan.",
                )
            )
        }
        if (spawnBlocked) {
            add(
                ValidationIssue(
                    code = "E_SPAWN_BLOCKED",
                    severity = IssueSeverity.ERROR,
                    message = "Spawn point is blocked by walls — clear space above the floor and rescan.",
                )
            )
        }
        if (!hasGoal) {
            add(
                ValidationIssue(
                    code = "W_NO_GOAL",
                    severity = IssueSeverity.WARNING,
                    message = "Tap the sheet to place the goal.",
                )
            )
        }
        if (goalBlocked) {
            add(
                ValidationIssue(
                    code = "W_GOAL_BLOCKED",
                    severity = IssueSeverity.WARNING,
                    message = "Goal overlaps a wall — tap the sheet to reposition it.",
                )
            )
        }
        if (multipleHeroes) {
            add(
                ValidationIssue(
                    code = "W_MULTIPLE_HEROES",
                    severity = IssueSeverity.WARNING,
                    message = "Multiple HERO doodles found — kept highest confidence; extras treated as walls.",
                )
            )
        }
        if (multipleGoals) {
            add(
                ValidationIssue(
                    code = "W_MULTIPLE_GOALS",
                    severity = IssueSeverity.WARNING,
                    message = "Multiple GOAL doodles found — kept highest confidence; extras treated as walls.",
                )
            )
        }
        if (ruleConflicts.isNotEmpty()) {
            val summary = ruleConflicts.joinToString(", ") { (kept, dropped) -> "$kept kept over $dropped" }
            add(
                ValidationIssue(
                    code = "W_RULE_CONFLICT",
                    severity = IssueSeverity.WARNING,
                    message = "Conflicting rules: $summary.",
                )
            )
        }
        if (aiUnavailable) {
            add(
                ValidationIssue(
                    code = "W_AI_UNAVAILABLE",
                    severity = IssueSeverity.INFO,
                    message = "AI: unavailable — using rules.",
                )
            )
        }
        if (noHeroDoodle) {
            add(
                ValidationIssue(
                    code = "W_NO_HERO_DOODLE",
                    severity = IssueSeverity.INFO,
                    message = "No HERO doodle — using default spawn and sprite.",
                )
            )
        }
    }

    /** True iff [issues] contains no [IssueSeverity.ERROR]. */
    fun canPlay(issues: List<ValidationIssue>): Boolean =
        issues.none { it.severity == IssueSeverity.ERROR }
}
