package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.ai.AiJsonParser
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Part H8 test suite: >= 20 cases covering extraction, cleaning, schema parsing, and F2–F4 validation.
 */
class AiJsonParserTest {
    @Test fun case01_validSketchJson() {
        val raw = """{"objects":[{"id":1,"type":"HERO","confidence":0.9},{"id":2,"type":"SPRING","confidence":0.8}],"rules":["MOON_GRAVITY"],"hero_power":"DOUBLE_JUMP","theme":"PAPER_DAY"}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1, 2))!!
        assertEquals(ObjectType.HERO, res.labels[1]?.first)
        assertEquals(ObjectType.SPRING, res.labels[2]?.first)
        assertEquals(listOf(Rule.MOON_GRAVITY), res.rules)
        assertEquals(HeroPower.DOUBLE_JUMP, res.heroPower)
        assertEquals(Theme.PAPER_DAY, res.theme)
    }

    @Test fun case02_markdownFencedJson() {
        val raw = "```json\n{\"objects\":[{\"id\":1,\"type\":\"COIN\",\"confidence\":0.9}]}\n```"
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.COIN, res.labels[1]?.first)
    }

    @Test fun case03_textBeforeAndAfterJson() {
        val raw = "Sure! Here is the answer: {\"objects\":[{\"id\":1,\"type\":\"SPIKE\",\"confidence\":0.75}]} Hope that helps."
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.SPIKE, res.labels[1]?.first)
    }

    @Test fun case04_trailingCommaCleaned() {
        val raw = """{"objects":[{"id":1,"type":"LAVA","confidence":0.8},],"rules":["ICE_FLOOR",],}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.LAVA, res.labels[1]?.first)
        assertEquals(listOf(Rule.ICE_FLOOR), res.rules)
    }

    @Test fun case05_unknownEnumDemotedToWall() {
        val raw = """{"objects":[{"id":1,"type":"DRAGON","confidence":0.95}],"rules":["FLYING"],"hero_power":"LASER","theme":"RAINBOW"}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.WALL, res.labels[1]?.first)
        assertTrue(res.rules.isEmpty())
        assertEquals(HeroPower.NONE, res.heroPower)
        assertNull(res.theme)
    }

    @Test fun case06_wrongCaseEnumAccepted() {
        val raw = """{"objects":[{"id":1,"type":"spring","confidence":0.7}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.SPRING, res.labels[1]?.first)
    }

    @Test fun case07_spacesAndHyphensInEnumAccepted() {
        val raw = """{"objects":[{"id":1,"type":"ice pad","confidence":0.7},{"id":2,"type":"fan-up","confidence":0.8}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1, 2))!!
        assertEquals(ObjectType.ICE_PAD, res.labels[1]?.first)
        assertEquals(ObjectType.FAN_UP, res.labels[2]?.first)
    }

    @Test fun case08_duplicateIdsKeepHighestConfidence() {
        val raw = """{"objects":[{"id":1,"type":"WALL","confidence":0.5},{"id":1,"type":"SPRING","confidence":0.9}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.SPRING, res.labels[1]?.first)
        assertEquals(0.9f, res.labels[1]!!.second, 1e-4f)
    }

    @Test fun case09_unknownCandidateIdDropped() {
        val raw = """{"objects":[{"id":99,"type":"GOAL","confidence":0.95},{"id":1,"type":"COIN","confidence":0.8}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertNull(res.labels[99])
        assertEquals(ObjectType.COIN, res.labels[1]?.first)
    }

    @Test fun case10_lowConfidenceDemotedToWall() {
        val raw = """{"objects":[{"id":1,"type":"LAVA","confidence":0.44}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.WALL, res.labels[1]?.first)
    }

    @Test fun case11_missingConfidenceDefaultsToPointSix() {
        val raw = """{"objects":[{"id":1,"type":"ENEMY"}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.ENEMY, res.labels[1]?.first)
        assertEquals(0.6f, res.labels[1]!!.second, 1e-4f)
    }

    @Test fun case12_confidenceClampedToZeroOne() {
        val raw = """{"objects":[{"id":1,"type":"COIN","confidence":2.5},{"id":2,"type":"LAVA","confidence":-1.0}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1, 2))!!
        assertEquals(1f, res.labels[1]!!.second, 1e-4f)
        assertEquals(ObjectType.WALL, res.labels[2]?.first)
    }

    @Test fun case13_twoHeroesKeepHighestConfidenceAndFlagWarning() {
        val raw = """{"objects":[{"id":1,"type":"HERO","confidence":0.6},{"id":2,"type":"HERO","confidence":0.95}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1, 2))!!
        assertTrue(res.multipleHeroes)
        assertEquals(ObjectType.WALL, res.labels[1]?.first)
        assertEquals(ObjectType.HERO, res.labels[2]?.first)
    }

    @Test fun case14_twoGoalsKeepHighestConfidenceAndFlagWarning() {
        val raw = """{"objects":[{"id":1,"type":"GOAL","confidence":0.9},{"id":2,"type":"GOAL","confidence":0.5}]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1, 2))!!
        assertTrue(res.multipleGoals)
        assertEquals(ObjectType.GOAL, res.labels[1]?.first)
        assertEquals(ObjectType.WALL, res.labels[2]?.first)
    }

    @Test fun case15_missingFieldsUseDefaults() {
        val raw = """{}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertTrue(res.labels.isEmpty())
        assertTrue(res.rules.isEmpty())
        assertEquals(HeroPower.NONE, res.heroPower)
        assertNull(res.theme)
    }

    @Test fun case16_nestedBracesInsideStringsHandledSafely() {
        val raw = """{"title":"Hero {Dash}","intro":"Reach } the {goal}!"}"""
        val mission = AiJsonParser.parseMission(raw)!!
        assertEquals("Hero {Dash}", mission.title)
        assertEquals("Reach } the {goal}!", mission.intro)
    }

    @Test fun case17_escapedQuotesInsideStringsHandledSafely() {
        val raw = """{"title":"\"Moon\" Run","intro":"Jump \"high\" now!"}"""
        val mission = AiJsonParser.parseMission(raw)
        assertNotNull(mission)
        assertTrue(mission!!.title.contains("Moon"))
    }

    @Test fun case18_emptyStringReturnsNull() {
        assertNull(AiJsonParser.parseAndValidateSketch("", listOf(1)))
        assertNull(AiJsonParser.parseAndValidateSketch("   ", listOf(1)))
    }

    @Test fun case19_jsonArrayReturnsNull() {
        assertNull(AiJsonParser.parseAndValidateSketch("[1,2,3]", listOf(1)))
    }

    @Test fun case20_truncatedJsonReturnsNull() {
        assertNull(AiJsonParser.parseAndValidateSketch("""{"objects":[{"id":1,"type":"COIN"""", listOf(1)))
    }

    @Test fun case21_extraKeysIgnored() {
        val raw = """{"objects":[{"id":1,"type":"COIN","confidence":0.8,"extra":123}],"foo":"bar"}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(ObjectType.COIN, res.labels[1]?.first)
    }

    @Test fun case22_heroPowerIgnoredWithoutHero() {
        val raw = """{"objects":[{"id":1,"type":"COIN","confidence":0.9}],"hero_power":"DASH"}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, listOf(1))!!
        assertEquals(HeroPower.NONE, res.heroPower)
    }

    @Test fun case23_conflictingRulesResolved() {
        val raw = """{"rules":["MOON_GRAVITY","HEAVY_GRAVITY","ICE_FLOOR","STICKY_FLOOR"]}"""
        val res = AiJsonParser.parseAndValidateSketch(raw, emptyList())!!
        assertEquals(listOf(Rule.MOON_GRAVITY, Rule.ICE_FLOOR), res.rules)
        assertEquals(2, res.ruleConflicts.size)
    }

    @Test fun case24_missionTextSanitisedAndLengthCapped() {
        val longTitle = "A".repeat(80)
        val longIntro = "**\"$longTitle $longTitle\"**\nnew line"
        val raw = """{"title":"$longTitle","intro":"${longIntro.replace("\"", "\\\"").replace("\n", "\\n")}"}"""
        val mission = AiJsonParser.parseMission(raw)!!
        assertEquals(AiJsonParser.MAX_TITLE_CHARS, mission.title.length)
        assertTrue(mission.intro.length <= AiJsonParser.MAX_INTRO_CHARS)
        assertTrue(!mission.intro.contains("*"))
    }
}
