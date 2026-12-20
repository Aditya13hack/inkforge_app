package com.chanakya4code.inkforge.core

import android.util.Log as AndroidLog

/**
 * Structured logger using the single InkForge logcat tag.
 */
object InkLog {
    private const val TAG = Config.LOG_TAG

    fun d(scope: String, message: String) {
        AndroidLog.d(TAG, "[$scope] $message")
    }

    fun i(scope: String, message: String) {
        AndroidLog.i(TAG, "[$scope] $message")
    }

    fun w(scope: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            AndroidLog.w(TAG, "[$scope] $message", throwable)
        } else {
            AndroidLog.w(TAG, "[$scope] $message")
        }
    }

    fun e(scope: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            AndroidLog.e(TAG, "[$scope] $message", throwable)
        } else {
            AndroidLog.e(TAG, "[$scope] $message")
        }
    }
}
