package com.chanakya4code.inkforge.core

/**
 * Single source of truth for all InkForge AI configuration constants.
 * Tuning must be done here and recorded in docs/PROGRESS.md.
 */
object Config {
    // Logging
    const val LOG_TAG = "InkForge"

    // Canvas / world coordinate conventions (Part E3)
    const val CANVAS_W = 1280
    const val CANVAS_H = 720
    const val WORLD_W_M = 16f
    const val WORLD_H_M = 9f
    const val PX_PER_M = 80f
    const val RULES_STRIP_PX = 86
    const val EDGE_MARGIN_PX = 8

    // Camera capture
    const val CAMERA_CAPTURE_MAX_W = 2560
    const val CAMERA_CAPTURE_MAX_H = 1440
    const val GUIDE_HEIGHT_FRACTION = 0.88f
    const val QUAD_MIN_AREA_FRACTION = 0.25f

    // Vision pipeline (Part G)
    const val BLOCKMAX_BLOCK_PX = 40
    const val BG_MIN_VALUE = 60
    const val INK_RATIO = 0.80f
    const val INK_COLOR_BG_RATIO = 0.92f
    const val COLOR_SAT_MIN = 0.45f
    const val COLOR_VAL_MIN = 0.25f
    const val COLOR_FRACTION_MIN = 0.35f
    const val INK_MIN_RATIO = 0.0005f
    const val INK_MAX_RATIO = 0.35f
    const val MIN_BLOB_AREA_PX = 30
    const val CANDIDATE_MIN_AREA_PX = 300
    const val CANDIDATE_MIN_SIDE_PX = 18
    const val CANDIDATE_MAX_W_PX = 320
    const val CANDIDATE_MAX_H_PX = 324
    const val MAX_CANDIDATES = 12
    const val WALL_CELL_PX = 4
    const val WALL_CELL_INK_MIN = 4
    const val WALL_DILATE_CELLS = 1
    const val MAX_WALL_RECTS = 5000

    // On-device AI (Part H)
    const val MODEL_FILE_NAME = "gemma-4-E2B-it.litertlm"
    const val MODEL_DIR_NAME = "models"
    const val MODEL_MIN_BYTES = 500L * 1024L * 1024L
    const val AI_IMAGE_LONG_SIDE = 768
    const val AI_CONFIDENCE_MIN = 0.45f
    const val AI_MAX_OUTPUT_TOKENS = 400
    const val AI_SKETCH_TIMEOUT_MS = 20_000L
    const val AI_VOICE_TIMEOUT_MS = 6_000L
    const val AI_MISSION_TIMEOUT_MS = 6_000L
    const val OCR_TIMEOUT_MS = 3_000L
    const val AI_TEMPERATURE = 0.2
    const val AI_TOP_K = 10
    const val AI_TOP_P = 0.9

    // Physics (Part I)
    const val PHYSICS_DT = 1f / 120f
    const val VEL_ITERS = 8
    const val POS_ITERS = 3
    const val MAX_STEPS_PER_FRAME = 6
    const val MAX_FRAME_DELTA_S = 0.05f
    const val HERO_RADIUS_M = 0.32f
    const val TINY_SCALE = 0.6f
    const val GIANT_SCALE = 1.6f
    const val GRAVITY_DEFAULT = 14f
    const val GRAVITY_MOON = 3.5f
    const val GRAVITY_HEAVY = 24f
    const val GRAVITY_MIN = 2.5f
    const val GRAVITY_MAX = 25f
    const val JUMP_HEIGHT_BASE_M = 1.8f
    const val JUMP_HEIGHT_MAX_M = 4.5f
    const val SPRING_HEIGHT_BASE_M = 4.0f
    const val SPRING_HEIGHT_MAX_M = 8.0f
    const val RUN_SPEED = 5.5f
    const val SPEED_MULT_DOUBLE = 1.6f
    const val GROUND_ACCEL = 40f
    const val AIR_ACCEL = 20f
    const val IDLE_BRAKE = 30f
    const val ICE_ACCEL = 4f
    const val ICE_BRAKE = 0.8f
    const val STICKY_ACCEL = 25f
    const val STICKY_SPEED_MULT = 0.6f
    const val COYOTE_S = 0.10f
    const val JUMP_BUFFER_S = 0.12f
    const val DASH_SPEED = 9f
    const val DASH_TIME_S = 0.18f
    const val DASH_COOLDOWN_S = 1.0f
    const val GLIDE_GRAVITY_SCALE = 0.25f
    const val ENEMY_SIZE_M = 0.6f
    const val ENEMY_SLOW = 1.0f
    const val ENEMY_NORMAL = 1.6f
    const val ENEMY_FAST = 2.6f
    const val HAZARD_SHRINK = 0.12f
    const val PIT_MARGIN_M = 2f
    const val RESPAWN_DELAY_S = 0.6f
    const val INVULN_S = 1.0f
    const val RESTITUTION_BOUNCY = 0.85f
    const val RESTITUTION_MAX = 0.95f
    const val FAN_ACCEL = 22f

    // Input / sensors / haptics (Part E4, Part J)
    const val TILT_DEADZONE = 0.08f
    const val TILT_FULL_ANGLE_DEG = 25f
    const val TILT_LOWPASS = 0.25f
    const val LUX_CAPTURE_WARN = 40f
    const val LUX_NIGHT = 60f
    const val LUX_DAY = 120f
    const val LUX_HOLD_MS = 1_000L
    const val HAPTIC_MIN_INTERVAL_MS = 60L

    // Telemetry (Part J4)
    const val TELEMETRY_PERIOD_MS = 1_000L
    const val FPS_WINDOW_FRAMES = 60
}
