package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.ai.SpeechAttempt
import com.chanakya4code.inkforge.ai.SpeechFallbackPlanner
import com.chanakya4code.inkforge.ai.SpeechMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechFallbackPlannerTest {
    @Test
    fun buildsOrderedOnDeviceThenSystemDefaultAttempts() {
        val attempts = SpeechFallbackPlanner.buildAttempts(
            onDeviceAvailable = true,
            standardAvailable = true,
            deviceLocaleTag = "en-GB",
        )
        assertEquals(
            listOf(
                SpeechAttempt(SpeechMode.ON_DEVICE, "en-GB"),
                SpeechAttempt(SpeechMode.ON_DEVICE, null),
                SpeechAttempt(SpeechMode.ONLINE, null),
            ),
            attempts,
        )
    }

    @Test
    fun fallsBackToSystemOnlyWhenOnDeviceUnavailable() {
        val attempts = SpeechFallbackPlanner.buildAttempts(
            onDeviceAvailable = false,
            standardAvailable = true,
            deviceLocaleTag = "en-IN",
        )
        assertEquals(
            listOf(
                SpeechAttempt(SpeechMode.ONLINE, "en-IN"),
                SpeechAttempt(SpeechMode.ONLINE, null),
            ),
            attempts,
        )
    }

    @Test
    fun retriesRecoverableServiceOrLanguageErrorsButNotNoMatchOrPermission() {
        assertTrue(SpeechFallbackPlanner.shouldRetryWithNext(12)) // ERROR_LANGUAGE_NOT_SUPPORTED
        assertTrue(SpeechFallbackPlanner.shouldRetryWithNext(13)) // ERROR_LANGUAGE_UNAVAILABLE
        assertTrue(SpeechFallbackPlanner.shouldRetryWithNext(11)) // ERROR_SERVER_DISCONNECTED
        assertTrue(SpeechFallbackPlanner.shouldRetryWithNext(5))  // ERROR_CLIENT
        assertTrue(SpeechFallbackPlanner.shouldRetryWithNext(2))  // ERROR_NETWORK
        assertFalse(SpeechFallbackPlanner.shouldRetryWithNext(7)) // ERROR_NO_MATCH
        assertFalse(SpeechFallbackPlanner.shouldRetryWithNext(6)) // ERROR_SPEECH_TIMEOUT
        assertFalse(SpeechFallbackPlanner.shouldRetryWithNext(9)) // ERROR_INSUFFICIENT_PERMISSIONS
        assertTrue(SpeechFallbackPlanner.describeError(13).contains("Offline speech pack"))
    }
}
