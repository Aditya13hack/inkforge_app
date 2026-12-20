package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.Surface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import org.jbox2d.common.Vec2
import org.jbox2d.dynamics.Body

/** Per-step result reported by [HeroController.step]. */
data class HeroStepOutcome(
    val grounded: Boolean,
    val jumped: Boolean,
    val doubleJumped: Boolean,
    val dashed: Boolean,
    val landedImpactSpeed: Float,
)

/**
 * Pure hero movement, jumping, coyote time, jump buffering, surfaces, and powers (Part I2).
 */
class HeroController(var power: HeroPower = HeroPower.NONE) {
    var facing: Int = 1
        private set

    var grounded: Boolean = false
        private set

    private var wasGrounded: Boolean = false
    private var coyoteTimer: Float = 0f
    private var jumpBufferTimer: Float = 0f
    private var airJumpsLeft: Int = 0
    private var dashTimer: Float = 0f
    private var dashDir: Int = 1
    private var dashCooldown: Float = 0f

    /** Clears transient timers on respawn or level start. */
    fun reset() {
        facing = 1
        grounded = false
        wasGrounded = false
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        airJumpsLeft = 0
        dashTimer = 0f
        dashDir = 1
        dashCooldown = 0f
    }

    /** Advances hero velocity and gravity scale right before `world.step(dt, ...)`. */
    fun step(
        dt: Float,
        heroBody: Body,
        radius: Float,
        raycaster: WallRaycaster,
        tilt: Float,
        jumpPressedEvent: Boolean,
        jumpHeld: Boolean,
        gravityMagnitude: Float,
        gravitySign: Int,
        baseSurface: Surface,
        onIcePad: Boolean,
        speedMult: Float,
    ): HeroStepOutcome {
        val g = gravityMagnitude.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
        val sign = if (gravitySign >= 0) 1 else -1

        if (abs(tilt) >= Config.TILT_DEADZONE) {
            facing = if (tilt > 0f) 1 else -1
        }

        val pos = heroBody.position
        val v = Vec2(heroBody.linearVelocity)
        val preGroundVelY = v.y

        grounded = isGrounded(pos.x, pos.y, radius, sign, raycaster)
        val landedImpact = if (grounded && !wasGrounded) {
            val approachSpeed = -preGroundVelY * sign
            if (approachSpeed > 0f) approachSpeed else 0f
        } else {
            0f
        }
        wasGrounded = grounded

        coyoteTimer = if (grounded) Config.COYOTE_S else max(0f, coyoteTimer - dt)
        jumpBufferTimer = if (jumpPressedEvent) Config.JUMP_BUFFER_S else max(0f, jumpBufferTimer - dt)
        if (dashCooldown > 0f) dashCooldown = max(0f, dashCooldown - dt)

        if (grounded) {
            airJumpsLeft = if (power == HeroPower.DOUBLE_JUMP) 1 else 0
        }

        val effectiveSurface = if (onIcePad) Surface.ICE else baseSurface
        val maxSpeed = Config.RUN_SPEED * speedMult *
            if (effectiveSurface == Surface.STICKY) Config.STICKY_SPEED_MULT else 1f
        val target = tilt.coerceIn(-1f, 1f) * maxSpeed
        val accel = if (grounded) {
            when (effectiveSurface) {
                Surface.ICE -> Config.ICE_ACCEL
                Surface.STICKY -> Config.STICKY_ACCEL
                Surface.NORMAL -> Config.GROUND_ACCEL
            }
        } else {
            Config.AIR_ACCEL
        }
        val brake = if (effectiveSurface == Surface.ICE) Config.ICE_BRAKE else Config.IDLE_BRAKE

        if (dashTimer > 0f) {
            v.x = dashDir * Config.DASH_SPEED
            dashTimer = max(0f, dashTimer - dt)
        } else if (grounded && abs(tilt) < Config.TILT_DEADZONE) {
            v.x = moveToward(v.x, 0f, brake * dt)
        } else {
            v.x = moveToward(v.x, target, accel * dt)
        }

        val jumpSpeed = computeJumpSpeed(g)
        var jumped = false
        var doubleJumped = false
        var dashed = false

        if (jumpBufferTimer > 0f && coyoteTimer > 0f) {
            v.y = sign * jumpSpeed
            jumpBufferTimer = 0f
            coyoteTimer = 0f
            jumped = true
        } else if (jumpPressedEvent && !grounded) {
            when (power) {
                HeroPower.DOUBLE_JUMP -> if (airJumpsLeft > 0) {
                    v.y = sign * 0.9f * jumpSpeed
                    airJumpsLeft--
                    doubleJumped = true
                }
                HeroPower.DASH -> if (dashCooldown <= 0f) {
                    dashTimer = Config.DASH_TIME_S
                    dashDir = facing
                    dashCooldown = Config.DASH_COOLDOWN_S
                    v.x = dashDir * Config.DASH_SPEED
                    dashed = true
                }
                HeroPower.NONE, HeroPower.LOW_GRAVITY_GLIDE -> Unit
            }
        }

        val gliding = power == HeroPower.LOW_GRAVITY_GLIDE &&
            jumpHeld &&
            !grounded &&
            v.y * sign < 0f
        heroBody.gravityScale = if (gliding) Config.GLIDE_GRAVITY_SCALE else 1f
        heroBody.linearVelocity = v

        return HeroStepOutcome(
            grounded = grounded,
            jumped = jumped,
            doubleJumped = doubleJumped,
            dashed = dashed,
            landedImpactSpeed = landedImpact,
        )
    }

    private fun isGrounded(
        x: Float,
        y: Float,
        radius: Float,
        gravitySign: Int,
        raycaster: WallRaycaster,
    ): Boolean {
        val length = radius + 0.10f
        val endY = y - gravitySign * length
        val xOffset = 0.6f * radius
        return raycaster.cast(x - xOffset, y, x - xOffset, endY) != null ||
            raycaster.cast(x, y, x, endY) != null ||
            raycaster.cast(x + xOffset, y, x + xOffset, endY) != null
    }

    companion object {
        /** Gravity-compensated jump apex height formula from Part E5 / I2. */
        fun computeJumpHeight(gravityMagnitude: Float): Float {
            val g = gravityMagnitude.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
            return (Config.JUMP_HEIGHT_BASE_M * sqrt(Config.GRAVITY_DEFAULT / g))
                .coerceIn(Config.JUMP_HEIGHT_BASE_M, Config.JUMP_HEIGHT_MAX_M)
        }

        /** Initial vertical launch speed to hit [computeJumpHeight]. */
        fun computeJumpSpeed(gravityMagnitude: Float): Float {
            val g = gravityMagnitude.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
            return sqrt(2f * g * computeJumpHeight(g))
        }

        /** Gravity-compensated spring bounce apex height (Part I4). */
        fun computeSpringHeight(gravityMagnitude: Float): Float {
            val g = gravityMagnitude.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
            return (Config.SPRING_HEIGHT_BASE_M * sqrt(Config.GRAVITY_DEFAULT / g))
                .coerceIn(Config.SPRING_HEIGHT_BASE_M, Config.SPRING_HEIGHT_MAX_M)
        }

        /** Initial vertical launch speed for springs. */
        fun computeSpringSpeed(gravityMagnitude: Float): Float {
            val g = gravityMagnitude.coerceIn(Config.GRAVITY_MIN, Config.GRAVITY_MAX)
            return sqrt(2f * g * computeSpringHeight(g))
        }

        /** Moves [current] toward [target] by at most [maxDelta]. */
        fun moveToward(current: Float, target: Float, maxDelta: Float): Float {
            val diff = target - current
            return if (abs(diff) <= maxDelta) target else current + if (diff > 0f) maxDelta else -maxDelta
        }
    }
}
