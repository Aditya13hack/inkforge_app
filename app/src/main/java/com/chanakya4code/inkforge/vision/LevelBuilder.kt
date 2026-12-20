package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.os.SystemClock
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.CompileStats
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.HeroSpec
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.LevelBlueprint
import com.chanakya4code.inkforge.domain.LevelObject
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.PhysicsSpec
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.domain.ValidationIssue
import java.nio.ByteBuffer
import java.util.UUID

/** Pure-Kotlin build output usable in JVM tests without Android Bitmaps. */
data class CoreBuildResult(
    val blueprint: LevelBlueprint,
    val issues: List<ValidationIssue>,
    val wallGrid: WallGridResult,
    val wallMask: ByteArray,
    val heroBlobId: Int?,
)

/** Android-level build output ready for Review preview and GameEngine launch. */
data class BuildResult(
    val core: CoreBuildResult,
    val wallMaskBitmap: Bitmap,
    val heroSpriteBitmap: Bitmap?,
) {
    val blueprint: LevelBlueprint get() = core.blueprint
    val issues: List<ValidationIssue> get() = core.issues
}

/**
 * Fast deterministic blueprint builder (Part G9, target <= ~300 ms).
 */
object LevelBuilder {
    /** Pure-Kotlin builder core (runs directly in JVM tests). */
    fun buildCore(
        analysis: CoreAnalysisResult,
        candidateLabels: Map<Int, CandidateLabel> = emptyMap(),
        rules: List<Rule> = emptyList(),
        theme: Theme = Theme.PAPER_DAY,
        heroPower: HeroPower = HeroPower.NONE,
        manualGoal: NRect? = null,
        mission: MissionText = MissionText("Drawn Ink Run", "Tilt to run, tap to jump, reach the goal."),
        rulesSource: String = "none",
        aiUsed: Boolean = false,
        aiMs: Long? = null,
        aiUnavailable: Boolean = true,
        overrideSpawnNorm: Pair<Float, Float>? = null,
        buildMs: Long = 0L,
    ): CoreBuildResult {
        val ruleMapping = RuleKeywordMapper.resolveConflicts(rules)
        val activeRules = ruleMapping.rules
        val physics = physicsFromRules(activeRules)

        // Resolve label per blob id.
        val blobType = HashMap<Int, ObjectType>()
        val blobConf = HashMap<Int, Float>()
        val blobSource = HashMap<Int, LabelSource>()

        for (blob in analysis.components.blobs) {
            blobType[blob.id] = ObjectType.WALL
            blobConf[blob.id] = 1f
            blobSource[blob.id] = LabelSource.DEFAULT
        }
        for (colorObj in analysis.colorObjects) {
            blobType[colorObj.blobId] = colorObj.type
            blobConf[colorObj.blobId] = colorObj.confidence
            blobSource[colorObj.blobId] = LabelSource.COLOR
        }
        for (cand in analysis.candidates) {
            val assigned = candidateLabels[cand.id] ?: continue
            blobType[cand.blobId] = assigned.type
            blobConf[cand.blobId] = assigned.confidence.coerceIn(0f, 1f)
            blobSource[cand.blobId] = assigned.source
        }

        // Enforce at most 1 HERO and 1 GOAL (keep highest confidence; tie-break lowest blob id).
        val heroBlobs = analysis.components.blobs.filter { blobType[it.id] == ObjectType.HERO }
        val multipleHeroes = heroBlobs.size > 1
        val chosenHeroBlob = heroBlobs.maxWithOrNull(
            compareBy<BlobStats> { blobConf[it.id] ?: 0f }.thenByDescending { -it.id }
        )
        if (multipleHeroes) {
            heroBlobs.filter { it.id != chosenHeroBlob?.id }.forEach {
                blobType[it.id] = ObjectType.WALL
                blobSource[it.id] = LabelSource.DEFAULT
            }
        }

        val goalBlobs = analysis.components.blobs.filter { blobType[it.id] == ObjectType.GOAL }
        val multipleGoals = goalBlobs.size > 1
        val chosenGoalBlob = goalBlobs.maxWithOrNull(
            compareBy<BlobStats> { blobConf[it.id] ?: 0f }.thenByDescending { -it.id }
        )
        if (multipleGoals) {
            goalBlobs.filter { it.id != chosenGoalBlob?.id }.forEach {
                blobType[it.id] = ObjectType.WALL
                blobSource[it.id] = LabelSource.DEFAULT
            }
        }

        // Build wall pixel mask (only blobs labelled WALL).
        val total = analysis.width * analysis.height
        val wallMask = ByteArray(total)
        val labels = analysis.components.labels
        for (i in 0 until total) {
            val id = labels[i]
            if (id != 0 && (blobType[id] ?: ObjectType.WALL) == ObjectType.WALL) {
                wallMask[i] = 1
            }
        }
        val wallGrid = WallRectBuilder.build(wallMask, analysis.width, analysis.height)

        // Collect non-wall, non-hero, non-goal objects.
        val objects = mutableListOf<LevelObject>()
        var nextObjId = 1
        for (blob in analysis.components.blobs) {
            val type = blobType[blob.id] ?: ObjectType.WALL
            if (type == ObjectType.WALL || type == ObjectType.HERO || type == ObjectType.GOAL) continue
            objects.add(
                LevelObject(
                    id = nextObjId++,
                    type = type,
                    rect = NRect(
                        cx = ((blob.minX + blob.maxX + 1) * 0.5f) / analysis.width,
                        cy = ((blob.minY + blob.maxY + 1) * 0.5f) / analysis.height,
                        w = blob.width.toFloat() / analysis.width,
                        h = blob.height.toFloat() / analysis.height,
                    ),
                    confidence = blobConf[blob.id] ?: 1f,
                    source = blobSource[blob.id] ?: LabelSource.DEFAULT,
                )
            )
        }

        // Resolve goal rect (auto-nudge up <= 1 m if overlapping wall).
        val rawGoalRect = manualGoal ?: chosenGoalBlob?.let { blob ->
            NRect(
                cx = ((blob.minX + blob.maxX + 1) * 0.5f) / analysis.width,
                cy = ((blob.minY + blob.maxY + 1) * 0.5f) / analysis.height,
                w = blob.width.toFloat() / analysis.width,
                h = blob.height.toFloat() / analysis.height,
            )
        }
        val (goalRect, goalBlocked) = resolveGoalRect(rawGoalRect, wallGrid, analysis.width, analysis.height)

        // Resolve hero spawn.
        val radiusPx = Config.HERO_RADIUS_M * physics.heroScale * Config.PX_PER_M
        var noGround = false
        var spawnBlocked = false
        var noHeroDoodle = chosenHeroBlob == null
        val heroSpawn: Pair<Float, Float> = when {
            overrideSpawnNorm != null -> {
                val px = overrideSpawnNorm.first * analysis.width
                val py = overrideSpawnNorm.second * analysis.height
                if (!SpawnFinder.overlapsWall(wallGrid, px, py, radiusPx)) {
                    overrideSpawnNorm
                } else {
                    when (val found = SpawnFinder.find(wallGrid, analysis.width, analysis.height, physics.heroScale)) {
                        is SpawnSearchResult.Found -> found.normX to found.normY
                        SpawnSearchResult.NoGround -> {
                            noGround = true
                            0.12f to 0.5f
                        }
                        SpawnSearchResult.Blocked -> {
                            spawnBlocked = true
                            0.12f to 0.5f
                        }
                    }
                }
            }
            chosenHeroBlob != null -> {
                val cxPx = (chosenHeroBlob.minX + chosenHeroBlob.maxX + 1) * 0.5f
                val baseCyPx = chosenHeroBlob.maxY - radiusPx
                val nudged = nudgeSpawnUp(cxPx, baseCyPx, radiusPx, wallGrid)
                if (nudged == null) {
                    spawnBlocked = true
                }
                val finalPy = nudged ?: baseCyPx
                (cxPx / analysis.width) to (finalPy / analysis.height)
            }
            else -> {
                noHeroDoodle = true
                when (val found = SpawnFinder.find(wallGrid, analysis.width, analysis.height, physics.heroScale)) {
                    is SpawnSearchResult.Found -> found.normX to found.normY
                    SpawnSearchResult.NoGround -> {
                        noGround = true
                        0.12f to 0.5f
                    }
                    SpawnSearchResult.Blocked -> {
                        spawnBlocked = true
                        0.12f to 0.5f
                    }
                }
            }
        }

        val issues = LevelValidator.validate(
            inkRatio = analysis.mask.inkRatio,
            exceededMaxWallRects = wallGrid.exceededMaxRects,
            noGround = noGround,
            spawnBlocked = spawnBlocked,
            hasGoal = goalRect != null,
            goalBlocked = goalBlocked,
            multipleHeroes = multipleHeroes,
            multipleGoals = multipleGoals,
            ruleConflicts = ruleMapping.conflictPairs,
            aiUnavailable = aiUnavailable,
            noHeroDoodle = noHeroDoodle,
        )

        val blueprint = LevelBlueprint(
            id = UUID.randomUUID().toString(),
            createdAtMs = System.currentTimeMillis(),
            missionTitle = mission.title,
            missionIntro = mission.intro,
            theme = theme,
            physics = physics,
            hero = HeroSpec(
                x = heroSpawn.first.coerceIn(0.03f, 0.97f),
                y = heroSpawn.second.coerceIn(0.12f, 0.95f),
                power = if (chosenHeroBlob != null) heroPower else HeroPower.NONE,
            ),
            goal = goalRect,
            objects = objects,
            wallRects = wallGrid.rects,
            rules = activeRules,
            stats = CompileStats(
                inkRatio = analysis.mask.inkRatio,
                blobCount = analysis.components.blobs.size,
                candidateCount = analysis.candidates.size,
                wallRectCount = wallGrid.rects.size,
                cvMs = analysis.timings.analyzeTotalMs + buildMs,
                aiMs = aiMs,
                aiUsed = aiUsed,
                rulesSource = rulesSource,
            ),
        )
        return CoreBuildResult(
            blueprint = blueprint,
            issues = issues,
            wallGrid = wallGrid,
            wallMask = wallMask,
            heroBlobId = chosenHeroBlob?.id,
        )
    }

    /** Full Android build including smooth ALPHA_8 wall mask bitmap and optional cropped hero sprite. */
    fun build(
        analysis: AnalysisResult,
        candidateLabels: Map<Int, CandidateLabel> = emptyMap(),
        rules: List<Rule> = analysis.rulesOcr.rules,
        theme: Theme = Theme.PAPER_DAY,
        heroPower: HeroPower = HeroPower.NONE,
        manualGoal: NRect? = null,
        mission: MissionText = MissionText("Drawn Ink Run", "Tilt to run, tap to jump, reach the goal."),
        rulesSource: String = if (analysis.rulesOcr.rules.isNotEmpty()) "ocr" else "none",
        aiUsed: Boolean = false,
        aiMs: Long? = null,
        aiUnavailable: Boolean = true,
        overrideSpawnNorm: Pair<Float, Float>? = null,
    ): BuildResult {
        val startMs = SystemClock.elapsedRealtime()
        val core = buildCore(
            analysis = analysis.core,
            candidateLabels = candidateLabels,
            rules = rules,
            theme = theme,
            heroPower = heroPower,
            manualGoal = manualGoal,
            mission = mission,
            rulesSource = rulesSource,
            aiUsed = aiUsed,
            aiMs = aiMs,
            aiUnavailable = aiUnavailable,
            overrideSpawnNorm = overrideSpawnNorm,
            buildMs = 0L,
        )
        val elapsedMs = SystemClock.elapsedRealtime() - startMs
        val updatedBlueprint = core.blueprint.copy(
            stats = core.blueprint.stats.copy(cvMs = analysis.timings.analyzeTotalMs + elapsedMs),
        )
        val wallMaskBitmap = createWallMaskBitmap(core.wallMask, analysis.core.width, analysis.core.height)
        val heroBlob = core.heroBlobId?.let { id -> analysis.core.components.blobs.firstOrNull { it.id == id } }
        val heroSprite = heroBlob?.let {
            SpriteCutter.cutSprite(analysis.warped, analysis.core.components.labels, it)
        }
        return BuildResult(
            core = core.copy(blueprint = updatedBlueprint),
            wallMaskBitmap = wallMaskBitmap,
            heroSpriteBitmap = heroSprite,
        )
    }

    /** Maps active [Rule] modifiers to clamped [PhysicsSpec] (Part I3). */
    fun physicsFromRules(rules: List<Rule>): PhysicsSpec {
        var gravity = Config.GRAVITY_DEFAULT
        var speedMult = 1f
        var restitution = 0f
        var surface = Surface.NORMAL
        var heroScale = 1f

        for (rule in rules) {
            when (rule) {
                Rule.MOON_GRAVITY -> gravity = Config.GRAVITY_MOON
                Rule.HEAVY_GRAVITY -> gravity = Config.GRAVITY_HEAVY
                Rule.ICE_FLOOR -> surface = Surface.ICE
                Rule.STICKY_FLOOR -> surface = Surface.STICKY
                Rule.BOUNCY -> restitution = Config.RESTITUTION_BOUNCY
                Rule.DOUBLE_SPEED -> speedMult = Config.SPEED_MULT_DOUBLE
                Rule.TINY_HERO -> heroScale = Config.TINY_SCALE
                Rule.GIANT_HERO -> heroScale = Config.GIANT_SCALE
            }
        }
        return PhysicsSpec(
            gravityY = gravity.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX),
            speedMultiplier = speedMult,
            restitution = restitution.coerceIn(0f, Config.RESTITUTION_MAX),
            surface = surface,
            heroScale = heroScale,
        )
    }

    private fun nudgeSpawnUp(cxPx: Float, startCyPx: Float, radiusPx: Float, wallGrid: WallGridResult): Float? {
        var nudge = 0f
        val maxNudgePx = 2.0f * Config.PX_PER_M
        val stepPx = 0.25f * Config.PX_PER_M
        while (nudge <= maxNudgePx + 0.5f) {
            val y = startCyPx - nudge
            if (y - radiusPx >= Config.RULES_STRIP_PX && !SpawnFinder.overlapsWall(wallGrid, cxPx, y, radiusPx)) {
                return y
            }
            nudge += stepPx
        }
        return null
    }

    private fun resolveGoalRect(
        goal: NRect?,
        wallGrid: WallGridResult,
        width: Int,
        height: Int,
    ): Pair<NRect?, Boolean> {
        if (goal == null) return null to false
        val wPx = goal.w * width
        val hPx = goal.h * height
        val cxPx = goal.cx * width
        val baseCyPx = goal.cy * height
        var nudge = 0f
        val maxNudgePx = 1.0f * Config.PX_PER_M
        val stepPx = 0.15f * Config.PX_PER_M
        while (nudge <= maxNudgePx + 0.5f) {
            val cy = baseCyPx - nudge
            val overlaps = SpawnFinder.rectOverlapsWall(
                wallGrid,
                cxPx - wPx * 0.5f,
                cy - hPx * 0.5f,
                cxPx + wPx * 0.5f,
                cy + hPx * 0.5f,
            )
            if (!overlaps) {
                return goal.copy(cy = cy / height) to false
            }
            nudge += stepPx
        }
        return goal to true
    }

    /** Creates an ALPHA_8 wall-ink bitmap from [wallMask] (Part J5 smooth rendering). */
    fun createWallMaskBitmap(wallMask: ByteArray, width: Int, height: Int): Bitmap {
        val alphaBytes = ByteArray(wallMask.size) { i -> if (wallMask[i].toInt() != 0) 0xFF.toByte() else 0 }
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(alphaBytes))
        return bmp
    }
}
