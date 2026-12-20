package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.domain.IssueSeverity
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.vision.LevelValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelValidatorTest {
    @Test
    fun emitsAllErrorWarningAndInfoCodes() {
        val issues = LevelValidator.validate(
            inkRatio = 0.0001f,
            exceededMaxWallRects = true,
            noGround = true,
            spawnBlocked = true,
            hasGoal = false,
            goalBlocked = true,
            multipleHeroes = true,
            multipleGoals = true,
            ruleConflicts = listOf(Rule.MOON_GRAVITY to Rule.HEAVY_GRAVITY),
            aiUnavailable = true,
            noHeroDoodle = true,
        )
        val codes = issues.map { it.code }.toSet()
        assertTrue(codes.containsAll(
            listOf(
                "E_NO_INK",
                "E_TOO_MUCH_INK",
                "E_NO_GROUND",
                "E_SPAWN_BLOCKED",
                "W_NO_GOAL",
                "W_GOAL_BLOCKED",
                "W_MULTIPLE_HEROES",
                "W_MULTIPLE_GOALS",
                "W_RULE_CONFLICT",
                "W_AI_UNAVAILABLE",
                "W_NO_HERO_DOODLE",
            )
        ))
        assertFalse(LevelValidator.canPlay(issues))
    }

    @Test
    fun warningsAloneDoNotBlockPlay() {
        val issues = LevelValidator.validate(
            inkRatio = 0.05f,
            exceededMaxWallRects = false,
            noGround = false,
            spawnBlocked = false,
            hasGoal = false,
            goalBlocked = false,
            multipleHeroes = false,
            multipleGoals = false,
            ruleConflicts = emptyList(),
            aiUnavailable = true,
            noHeroDoodle = true,
        )
        assertTrue(issues.all { it.severity != IssueSeverity.ERROR })
        assertTrue(LevelValidator.canPlay(issues))
    }
}
