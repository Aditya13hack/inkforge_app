package com.chanakya4code.inkforge.core

/** Failure reasons returned by on-device AI operations (Part H1). */
enum class AiFailure {
    MODEL_MISSING,
    ENGINE_ERROR,
    TIMEOUT,
    INVALID_OUTPUT,
    BUSY,
    DISABLED,
    OUT_OF_MEMORY,
}

/** Result wrapper carrying execution duration in milliseconds on success (Part H1). */
sealed interface AiResult<out T> {
    data class Ok<T>(val value: T, val ms: Long) : AiResult<T>
    data class Fail(val reason: AiFailure, val detail: String? = null) : AiResult<Nothing>
}

/** Lifecycle state exposed by LiteRtEngineHolder for the honest status chip (Part H1). */
enum class AiStatus {
    NOT_STARTED,
    MODEL_MISSING,
    LOADING,
    READY_GPU,
    READY_CPU,
    ERROR,
    UNLOADED,
}
