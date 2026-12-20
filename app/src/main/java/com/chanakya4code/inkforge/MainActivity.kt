package com.chanakya4code.inkforge

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.chanakya4code.inkforge.ui.DebugSpikeScreen
import com.chanakya4code.inkforge.ui.theme.InkForgeAITheme

/**
 * Single-activity host for InkForge AI. Shows the Phase 0 verification spike screen in debug builds.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        setContent {
            InkForgeAITheme {
                if (isDebuggable) {
                    DebugSpikeScreen(activity = this)
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("InkForge AI")
                    }
                }
            }
        }
    }
}
