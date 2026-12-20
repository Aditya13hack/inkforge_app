package com.chanakya4code.inkforge.game

import android.graphics.Bitmap
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.HapticEvent
import com.chanakya4code.inkforge.core.HapticsManager
import com.chanakya4code.inkforge.core.SfxEvent
import com.chanakya4code.inkforge.core.SoundManager
import com.chanakya4code.inkforge.core.TelemetryMonitor
import com.chanakya4code.inkforge.domain.GamePhase
import com.chanakya4code.inkforge.domain.GameSnapshot
import com.chanakya4code.inkforge.domain.LevelBlueprint
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jbox2d.common.Vec2

/** Lightweight pooled burst particle in world coordinates (Part J5, max 200). */
class Particle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 0.4f
    var size: Float = 0.08f
    var colorArgb: Int = 0xFFFFFFFF.toInt()
}

/**
 * Owns the fixed-step simulation loop, command queue, state machine, and pooled particles.
 * Must be stepped only from the single game/render thread (Part E2).
 */
class GameEngine(
    val blueprint: LevelBlueprint,
    private val haptics: HapticsManager? = null,
    val telemetry: TelemetryMonitor = TelemetryMonitor(),
    var wallMaskBitmap: Bitmap? = null,
    var heroSpriteBitmap: Bitmap? = null,
    private val initialCoins: Int = 0,
    private val initialDeaths: Int = 0,
    private val sound: SoundManager? = null,
) {
    private val commandQueue = ConcurrentLinkedQueue<GameCommand>()
    private val jumpPressedFlag = AtomicBoolean(false)

    @Volatile var tiltInput: Float = 0f
    @Volatile var jumpHeld: Boolean = false
    @Volatile var paused: Boolean = false

    lateinit var builtWorld: BuiltWorld
        private set
    val heroController = HeroController(blueprint.hero.power)
    val triggerSystem = TriggerSystem(blueprint.objects, blueprint.goal)
    val enemySystem = EnemySystem()
    val director = AdaptiveDirector(CoordinateMapper.nToWorld(blueprint.hero.x, blueprint.hero.y).x)
    val particles = Array(MAX_PARTICLES) { Particle() }

    var phase: GamePhase = GamePhase.PLAYING
        private set
    var theme: Theme = blueprint.theme
        private set
    var themeOverridden: Boolean = false
        private set
    var gravityMagnitude: Float = blueprint.physics.gravityY.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
        private set
    var gravitySign: Int = 1
        private set
    var baseSurface: Surface = blueprint.physics.surface
        private set
    var speedMultiplier: Float = blueprint.physics.speedMultiplier
        private set
    var heroScale: Float = blueprint.physics.heroScale.coerceIn(Config.TINY_SCALE, Config.GIANT_SCALE)
        private set

    var coinsCollected: Int = initialCoins
        private set
    val coinsTotal: Int = blueprint.objects.count { it.type == com.chanakya4code.inkforge.domain.ObjectType.COIN } + initialCoins
    var deaths: Int = initialDeaths
        private set
    var elapsedSec: Float = 0f
        private set
    var worldTimeSec: Float = 0f
        private set
    var invulnTimer: Float = 0f
        private set

    private var dyingTimer: Float = 0f
    private var accumulator: Float = 0f
    private var lastSnapshotPushSec: Float = -1f
    @Volatile private var activeCaption: String? = null
    @Volatile private var captionTimer: Float = 0f
    private var respawnPoint: Point2D = CoordinateMapper.nToWorld(blueprint.hero.x, blueprint.hero.y)
    private var particleCursor = 0

    private val _snapshot: MutableStateFlow<GameSnapshot>
    val snapshot: StateFlow<GameSnapshot>

    init {
        rebuildWorld()
        _snapshot = MutableStateFlow(buildSnapshot())
        snapshot = _snapshot.asStateFlow()
    }

    /** Enqueues a thread-safe [GameCommand] to execute on the game thread at frame start. */
    fun enqueue(command: GameCommand) {
        commandQueue.offer(command)
    }

    /** Records a one-shot jump/power button press from any thread. */
    fun pressJump() {
        jumpPressedFlag.set(true)
    }

    /** Shows a temporary Game Master caption for [durationSec]. */
    fun showCaption(text: String, durationSec: Float = 3f) {
        activeCaption = text
        captionTimer = durationSec
        pushSnapshotNow()
    }

    /** Toggles pause state safely. */
    fun togglePause() {
        if (phase == GamePhase.WON) return
        paused = !paused
        phase = if (paused) GamePhase.PAUSED else GamePhase.PLAYING
        pushSnapshotNow()
    }

    /** Returns last grounded hero position in normalized coordinates for Rescan-to-fix (Part I9). */
    fun lastGroundedNorm(): Pair<Float, Float>? =
        director.lastGroundedSample()?.let { pt ->
            val n = CoordinateMapper.worldToN(pt.x, pt.y)
            n.x.coerceIn(0.03f, 0.97f) to n.y.coerceIn(0.12f, 0.95f)
        }

    /** Applies an automatic ambient-light theme switch unless overridden by user/voice (Part J1). */
    fun applyAutoTheme(newTheme: Theme) {
        if (themeOverridden) return
        if (theme != newTheme) {
            theme = newTheme
            pushSnapshotNow()
        }
    }

    /** Restarts the current level cleanly. */
    fun restartLevel() {
        commandQueue.clear()
        jumpPressedFlag.set(false)
        paused = false
        phase = GamePhase.PLAYING
        theme = blueprint.theme
        themeOverridden = false
        gravityMagnitude = blueprint.physics.gravityY.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
        gravitySign = 1
        baseSurface = blueprint.physics.surface
        speedMultiplier = blueprint.physics.speedMultiplier
        heroScale = blueprint.physics.heroScale.coerceIn(Config.TINY_SCALE, Config.GIANT_SCALE)
        coinsCollected = 0
        deaths = 0
        elapsedSec = 0f
        dyingTimer = 0f
        invulnTimer = 0f
        accumulator = 0f
        respawnPoint = CoordinateMapper.nToWorld(blueprint.hero.x, blueprint.hero.y)
        director.reset()
        triggerSystem.resetAll()
        clearParticles()
        rebuildWorld()
        pushSnapshotNow()
    }

    /** Advances simulation by [rawDtSec] using fixed-step physics (clamped to 0.05 s). */
    fun update(rawDtSec: Float) {
        val dt = rawDtSec.coerceIn(0f, Config.MAX_FRAME_DELTA_S)
        worldTimeSec += dt
        if (captionTimer > 0f) {
            captionTimer = max(0f, captionTimer - dt)
            if (captionTimer <= 0f) activeCaption = null
        }

        drainCommands()
        updateParticles(dt)

        if (paused || phase == GamePhase.PAUSED) {
            maybePushSnapshot()
            return
        }

        when (phase) {
            GamePhase.WON -> {
                maybePushSnapshot()
                return
            }
            GamePhase.DYING -> {
                dyingTimer -= dt
                if (dyingTimer <= 0f) {
                    respawnHero()
                }
                maybePushSnapshot()
                return
            }
            GamePhase.PLAYING -> {
                elapsedSec += dt
                if (invulnTimer > 0f) invulnTimer = max(0f, invulnTimer - dt)
                accumulator += dt
                var steps = 0
                while (accumulator >= Config.PHYSICS_DT && steps < Config.MAX_STEPS_PER_FRAME) {
                    fixedStep(Config.PHYSICS_DT)
                    accumulator -= Config.PHYSICS_DT
                    steps++
                    if (phase != GamePhase.PLAYING) {
                        accumulator = 0f
                        break
                    }
                }
            }
            GamePhase.PAUSED -> Unit
        }
        maybePushSnapshot()
    }

    /** Reports an unhandled render-thread error to the UI snapshot. */
    fun reportRenderError(message: String) {
        _snapshot.value = buildSnapshot().copy(renderError = message)
    }

    private fun rebuildWorld() {
        builtWorld = JBox2dWorldBuilder.build(blueprint, gravitySign)
        heroController.power = blueprint.hero.power
        heroController.reset()
        enemySystem.loadFromBlueprint(blueprint.objects, builtWorld.wallRaycaster())
    }

    private fun fixedStep(dt: Float) {
        val raycaster = builtWorld.wallRaycaster()
        val heroPos = builtWorld.heroBody.position
        val onIcePad = triggerSystem.runtimeObjects.any { obj ->
            obj.type == com.chanakya4code.inkforge.domain.ObjectType.ICE_PAD &&
                TriggerSystem.circleIntersectsRect(
                    heroPos.x,
                    heroPos.y,
                    builtWorld.heroRadius,
                    WorldRect(obj.rect.cx, obj.rect.cy + gravitySign * 0.15f, obj.rect.w, obj.rect.h + 0.3f),
                )
        }

        val jumpPressed = jumpPressedFlag.getAndSet(false)
        val heroOutcome = heroController.step(
            dt = dt,
            heroBody = builtWorld.heroBody,
            radius = builtWorld.heroRadius,
            raycaster = raycaster,
            tilt = tiltInput,
            jumpPressedEvent = jumpPressed,
            jumpHeld = jumpHeld,
            gravityMagnitude = gravityMagnitude,
            gravitySign = gravitySign,
            baseSurface = baseSurface,
            onIcePad = onIcePad,
            speedMult = speedMultiplier,
        )

        if (heroOutcome.landedImpactSpeed > HARD_LANDING_SPEED_MPS) {
            haptics?.play(HapticEvent.HARD_LANDING)
            spawnBurst(heroPos.x, heroPos.y - builtWorld.heroRadius * gravitySign, 6, 0xFFBBBBBB.toInt())
        }
        director.updateGroundedSample(dt, heroOutcome.grounded, heroPos.x, heroPos.y)

        builtWorld.world.step(dt, Config.VEL_ITERS, Config.POS_ITERS)

        val postPos = builtWorld.heroBody.position
        val postVel = Vec2(builtWorld.heroBody.linearVelocity)

        // Fall out of bounds check (Part I1).
        val fellOut = (gravitySign >= 0 && postPos.y < -Config.PIT_MARGIN_M) ||
            (gravitySign < 0 && postPos.y > Config.WORLD_H_M + Config.PIT_MARGIN_M) ||
            abs(postPos.y) > Config.WORLD_H_M + 20f
        if (fellOut) {
            triggerDeath(postPos.x, postPos.y)
            return
        }

        val triggerOutcome = triggerSystem.step(
            dt = dt,
            heroX = postPos.x,
            heroY = postPos.y,
            heroRadius = builtWorld.heroRadius,
            heroVy = postVel.y,
            gravityMagnitude = gravityMagnitude,
            gravitySign = gravitySign,
            invulnerable = invulnTimer > 0f,
        )
        if (triggerOutcome.coinsCollected.isNotEmpty()) {
            coinsCollected += triggerOutcome.coinsCollected.size
            haptics?.play(HapticEvent.COIN)
            sound?.play(SfxEvent.COIN, rate = (0.95f + 0.05f * (coinsCollected % 5)).coerceAtMost(1.3f))
            triggerOutcome.coinsCollected.forEach { pt ->
                spawnBurst(pt.x, pt.y, 10, 0xFFFFD54F.toInt())
            }
        }
        if (triggerOutcome.bouncedSpring) {
            haptics?.play(HapticEvent.SPRING)
            sound?.play(SfxEvent.SPRING, rate = (1.15f - 0.02f * gravityMagnitude).coerceIn(0.85f, 1.25f))
            spawnBurst(postPos.x, postPos.y - builtWorld.heroRadius * gravitySign, 10, 0xFF4FC3F7.toInt())
        }
        triggerOutcome.newVy?.let { newVy ->
            builtWorld.heroBody.linearVelocity = Vec2(postVel.x, newVy)
        }
        triggerOutcome.activatedCheckpoint?.let { cp ->
            respawnPoint = Point2D(cp.x, cp.y)
        }
        if (triggerOutcome.reachedGoal) {
            phase = GamePhase.WON
            haptics?.play(HapticEvent.GOAL)
            sound?.play(SfxEvent.GOAL)
            spawnBurst(postPos.x, postPos.y, 28, 0xFF66BB6A.toInt())
            pushSnapshotNow()
            return
        }
        if (triggerOutcome.hitHazard) {
            triggerDeath(postPos.x, postPos.y)
            return
        }

        val currentVy = builtWorld.heroBody.linearVelocity.y
        val enemyOutcome = enemySystem.step(
            dt = dt,
            raycaster = raycaster,
            heroX = postPos.x,
            heroY = postPos.y,
            heroRadius = builtWorld.heroRadius,
            heroVy = currentVy,
            gravityMagnitude = gravityMagnitude,
            gravitySign = gravitySign,
            invulnerable = invulnTimer > 0f,
        )
        if (enemyOutcome.stompedPoints.isNotEmpty()) {
            haptics?.play(HapticEvent.STOMP)
            enemyOutcome.stompedPoints.forEach { pt -> spawnBurst(pt.x, pt.y, 14, 0xFFCE93D8.toInt()) }
        }
        enemyOutcome.bounceVy?.let { bounce ->
            val vel = builtWorld.heroBody.linearVelocity
            builtWorld.heroBody.linearVelocity = Vec2(vel.x, bounce)
        }
        if (enemyOutcome.hitHero) {
            triggerDeath(postPos.x, postPos.y)
        }
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commandQueue.poll() ?: break
            applyCommand(cmd)
        }
    }

    private fun applyCommand(cmd: GameCommand) {
        when (cmd) {
            is GameCommand.SetGravity -> {
                when (cmd.preset) {
                    GravityPreset.MOON -> gravityMagnitude = Config.GRAVITY_MOON
                    GravityPreset.EARTH -> gravityMagnitude = Config.GRAVITY_DEFAULT
                    GravityPreset.HEAVY -> gravityMagnitude = Config.GRAVITY_HEAVY
                    GravityPreset.FLIP -> gravitySign = -gravitySign
                }
                builtWorld.world.gravity = Vec2(0f, -gravityMagnitude * gravitySign)
                builtWorld.heroBody.setAwake(true)
            }
            is GameCommand.SetSurface -> baseSurface = cmd.surface
            is GameCommand.SetSpeed -> {
                speedMultiplier = when (cmd.preset) {
                    SpeedPreset.NORMAL -> 1f
                    SpeedPreset.DOUBLE -> Config.SPEED_MULT_DOUBLE
                }
            }
            is GameCommand.SetTheme -> {
                theme = cmd.theme
                themeOverridden = true
            }
            is GameCommand.ScaleHero -> {
                heroScale = when (cmd.size) {
                    HeroSize.TINY -> Config.TINY_SCALE
                    HeroSize.NORMAL -> 1f
                    HeroSize.GIANT -> Config.GIANT_SCALE
                }
                builtWorld.rescaleHero(Config.HERO_RADIUS_M * heroScale, gravitySign)
            }
            is GameCommand.SpawnEnemies -> {
                val pos = builtWorld.heroBody.position
                enemySystem.spawnNearHero(pos.x, pos.y, cmd.count, cmd.speed, builtWorld.wallRaycaster())
            }
            GameCommand.ResetToBlueprint -> {
                gravityMagnitude = blueprint.physics.gravityY.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
                gravitySign = 1
                baseSurface = blueprint.physics.surface
                speedMultiplier = blueprint.physics.speedMultiplier
                heroScale = blueprint.physics.heroScale.coerceIn(Config.TINY_SCALE, Config.GIANT_SCALE)
                theme = blueprint.theme
                themeOverridden = false
                builtWorld.world.gravity = Vec2(0f, -gravityMagnitude * gravitySign)
                builtWorld.rescaleHero(Config.HERO_RADIUS_M * heroScale, gravitySign)
            }
        }
        pushSnapshotNow()
    }

    private fun triggerDeath(x: Float, y: Float) {
        if (phase != GamePhase.PLAYING) return
        deaths++
        phase = GamePhase.DYING
        dyingTimer = Config.RESPAWN_DELAY_S
        haptics?.play(HapticEvent.DEATH)
        sound?.play(SfxEvent.DEATH)
        spawnBurst(x, y, 24, 0xFFFF5252.toInt())

        val reactions = director.onDeath(x, y, triggerSystem.checkpoints)
        for (reaction in reactions) {
            when (reaction) {
                is DirectorReaction.AddCheckpoint -> {
                    triggerSystem.checkpoints.add(RuntimeCheckpoint(reaction.x, reaction.y, activated = false))
                    showCaption(reaction.caption, 3.5f)
                }
                is DirectorReaction.AssistEnemies -> {
                    enemySystem.scaleAllSpeeds(reaction.speedFactor)
                    showCaption(reaction.caption, 3.5f)
                }
            }
        }
        pushSnapshotNow()
    }

    private fun respawnHero() {
        builtWorld.heroBody.setTransform(Vec2(respawnPoint.x, respawnPoint.y), 0f)
        builtWorld.heroBody.linearVelocity = Vec2(0f, 0f)
        builtWorld.heroBody.setAwake(true)
        heroController.reset()
        invulnTimer = Config.INVULN_S
        phase = GamePhase.PLAYING
        pushSnapshotNow()
    }

    private fun spawnBurst(x: Float, y: Float, count: Int, colorArgb: Int) {
        for (i in 0 until count) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            val angle = (i.toFloat() / count) * 6.283185f + (worldTimeSec * 3.1f)
            val speed = 1.6f + (i % 4) * 0.9f
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed + 1.2f
            p.life = 0.45f
            p.maxLife = 0.45f
            p.size = 0.06f + (i % 3) * 0.025f
            p.colorArgb = colorArgb
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= 9f * dt
        }
    }

    private fun clearParticles() {
        for (p in particles) p.active = false
    }

    private fun maybePushSnapshot() {
        if (worldTimeSec - lastSnapshotPushSec >= SNAPSHOT_PERIOD_S) {
            pushSnapshotNow()
        }
    }

    private fun pushSnapshotNow() {
        lastSnapshotPushSec = worldTimeSec
        _snapshot.value = buildSnapshot()
    }

    private fun buildSnapshot(): GameSnapshot = GameSnapshot(
        phase = phase,
        levelTitle = blueprint.missionTitle,
        coinsCollected = coinsCollected,
        coinsTotal = coinsTotal,
        deaths = deaths,
        elapsedSec = elapsedSec,
        gravityMagnitude = gravityMagnitude,
        gravitySign = gravitySign,
        surface = baseSurface,
        speedMultiplier = speedMultiplier,
        heroScale = heroScale,
        theme = theme,
        fps = telemetry.fps,
        worstFrameMs = telemetry.worstFrameMs,
        refreshRateHz = telemetry.refreshRateHz,
        maxRefreshRateHz = telemetry.maxRefreshRateHz,
        caption = activeCaption,
    )

    companion object {
        const val MAX_PARTICLES = 200
        private const val HARD_LANDING_SPEED_MPS = 6f
        private const val SNAPSHOT_PERIOD_S = 0.1f
    }
}
