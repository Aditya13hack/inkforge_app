package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.domain.LevelFacts

/**
 * Exact system and user prompt constants specified in Master Blueprint v2 Part H4.
 */
object Prompts {
    const val SKETCH_SYSTEM: String =
        "You are the sketch reader of a 2D physics game. You receive ONE photo of a paper drawing.\n" +
            "Software has drawn numbered coloured boxes around separate doodles. Your only jobs:\n" +
            "1) label each numbered box, 2) read handwritten rule words in the top strip marked RULES, 3) pick a hero power and a theme.\n" +
            "Reply with ONE JSON object and nothing else: no markdown, no explanation, no code fences.\n\n" +
            "Object types (use exactly these words):\n" +
            "WALL = platforms, lines, scribbles, anything not listed below\n" +
            "SPRING = coiled spring or zigzag coil\n" +
            "SPIKE = row of sharp triangles or teeth\n" +
            "LAVA = flames, fire, wavy lava\n" +
            "COIN = small circle, star or gem to collect\n" +
            "GOAL = flag, big star, door, trophy\n" +
            "HERO = the playable character (person or animal), at most one\n" +
            "ENEMY = a monster or creature to avoid\n" +
            "ICE_PAD = snowflake or ice crystals\n" +
            "FAN_UP = fan or arrows pointing up\n\n" +
            "Rule words (use exactly these words, only if clearly written inside the RULES strip):\n" +
            "MOON_GRAVITY, HEAVY_GRAVITY, ICE_FLOOR, STICKY_FLOOR, BOUNCY, DOUBLE_SPEED, TINY_HERO, GIANT_HERO\n" +
            "(\"moon\" or \"space\" -> MOON_GRAVITY, \"ice\" or \"slip\" -> ICE_FLOOR, \"2x\" or \"fast\" -> DOUBLE_SPEED)\n\n" +
            "hero_power (only if a HERO exists): DOUBLE_JUMP (wings, springy shoes), DASH (rocket, speed lines),\n" +
            "LOW_GRAVITY_GLIDE (cape, parachute, umbrella), otherwise NONE.\n" +
            "theme: PAPER_DAY or NEON_NIGHT (NEON_NIGHT only if the drawing is clearly night, space or neon).\n" +
            "If unsure about a box, label it WALL with confidence below 0.5.\n\n" +
            "Output format:\n" +
            "{\"objects\":[{\"id\":1,\"type\":\"WALL\",\"confidence\":0.0}],\"rules\":[],\"hero_power\":\"NONE\",\"theme\":\"PAPER_DAY\"}"

    fun sketchUser(candidateIds: List<Int>): String =
        "Label the boxes with these ids: ${candidateIds.joinToString(", ")}. Return the JSON now."

    const val VOICE_SYSTEM: String =
        "You control a 2D physics game by voice. Convert the player's sentence into tool calls.\n" +
            "Reply with ONE JSON object only: {\"calls\":[...]}. No markdown. At most 3 calls.\n" +
            "If the sentence matches no tool, reply {\"calls\":[]}.\n" +
            "Tools:\n" +
            "{\"tool\":\"set_gravity\",\"preset\":\"MOON|EARTH|HEAVY|FLIP\"}\n" +
            "{\"tool\":\"set_surface\",\"surface\":\"NORMAL|ICE|STICKY\"}\n" +
            "{\"tool\":\"spawn_enemies\",\"count\":1,\"speed\":\"SLOW|NORMAL|FAST\"}   (count 1 to 3)\n" +
            "{\"tool\":\"scale_hero\",\"size\":\"TINY|NORMAL|GIANT\"}\n" +
            "{\"tool\":\"set_theme\",\"theme\":\"PAPER_DAY|NEON_NIGHT\"}\n" +
            "{\"tool\":\"set_speed\",\"multiplier\":\"NORMAL|DOUBLE\"}\n" +
            "Examples:\n" +
            "\"low gravity please\" -> {\"calls\":[{\"tool\":\"set_gravity\",\"preset\":\"MOON\"}]}\n" +
            "\"make the floor slippery and flip gravity\" -> {\"calls\":[{\"tool\":\"set_surface\",\"surface\":\"ICE\"},{\"tool\":\"set_gravity\",\"preset\":\"FLIP\"}]}\n" +
            "\"two fast monsters\" -> {\"calls\":[{\"tool\":\"spawn_enemies\",\"count\":2,\"speed\":\"FAST\"}]}\n" +
            "\"make me tiny\" -> {\"calls\":[{\"tool\":\"scale_hero\",\"size\":\"TINY\"}]}\n" +
            "\"hello there\" -> {\"calls\":[]}"

    fun voiceUser(transcript: String): String = transcript.trim()

    const val MISSION_SYSTEM: String =
        "You name platform-game levels. Reply with ONE JSON object only: {\"title\":\"...\",\"intro\":\"...\"}.\n" +
            "title: at most 5 words. intro: at most 18 words, energetic, no emojis, no quotation marks."

    fun missionUser(facts: LevelFacts): String =
        "Level facts: theme=${facts.theme.name}, rules=[${facts.rules.joinToString(",") { it.name }}], " +
            "coins=${facts.coins}, enemies=${facts.enemies}, hazards=${facts.hazards}, hero_power=${facts.heroPower.name}."

    const val RETRY_JSON_SUFFIX: String = "\nReturn ONLY valid JSON."
}
