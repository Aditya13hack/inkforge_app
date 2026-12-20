package com.chanakya4code.inkforge.domain

/** Severity levels for deterministic level validation issues (Part F5). */
enum class IssueSeverity {
    ERROR,
    WARNING,
    INFO,
}

/** Deterministic validation finding displayed on Review. Errors disable PLAY. */
data class ValidationIssue(
    val code: String,
    val severity: IssueSeverity,
    val message: String,
)
