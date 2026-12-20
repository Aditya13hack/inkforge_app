package com.chanakya4code.inkforge.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.os.Build
import android.util.Size
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

private enum class ActiveSpikeView { NONE, CAMERA_D, SURFACE_E }

/**
 * Phase 0 debug-only verification screen exposing Spikes B–E and SpeechRecognizer probe.
 */
@Composable
fun DebugSpikeScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var output by remember {
        mutableStateOf(
            "Phase 0 Verification Spikes Ready.\n" +
                "Spike A (JBox2D): runs as JVM unit test (SpikeAJBox2dTest).\n" +
                SpikeHelpers.probeSpeechRecognizer(context)
        )
    }
    var isBusy by remember { mutableStateOf(false) }
    var activeView by remember { mutableStateOf(ActiveSpikeView.NONE) }
    var captureTrigger by remember { mutableStateOf(0) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            activeView = ActiveSpikeView.CAMERA_D
            output = "Spike D (CameraX): preview active. Tap Capture Photo to test capped capture."
        } else {
            activeView = ActiveSpikeView.NONE
            output = "Spike D (CameraX): CAMERA permission denied."
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10151F))
            .safeDrawingPadding()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "InkForge AI — Phase 0 Spikes",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF7CF7FF),
            )
            Text(
                text = "Spike A: JVM test (SpikeAJBox2dTest)",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C4D9),
            )

            Button(
                enabled = !isBusy,
                onClick = {
                    activeView = ActiveSpikeView.NONE
                    isBusy = true
                    output = "Running Spike B (ML Kit OCR)…"
                    scope.launch {
                        output = SpikeHelpers.runOcrSpike() + "\n" + SpikeHelpers.probeSpeechRecognizer(context)
                        isBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Spike B: ML Kit OCR ('MOON')")
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    activeView = ActiveSpikeView.NONE
                    isBusy = true
                    output = "Running Spike C (LiteRT-LM)… may take several seconds."
                    scope.launch {
                        output = SpikeHelpers.runLiteRtSpike(context)
                        isBusy = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Spike C: LiteRT-LM Smoke Test")
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        activeView = ActiveSpikeView.CAMERA_D
                        output = "Spike D (CameraX): preview active. Tap Capture Photo."
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Spike D: CameraX Open")
            }

            if (activeView == ActiveSpikeView.CAMERA_D) {
                OutlinedButton(
                    onClick = { captureTrigger++ },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Capture Photo (Capped)")
                }
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    activeView = ActiveSpikeView.SURFACE_E
                    output = "Spike E (SurfaceView): running render loop…"
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Spike E: SurfaceView FPS")
            }

            if (activeView != ActiveSpikeView.NONE) {
                OutlinedButton(
                    onClick = { activeView = ActiveSpikeView.NONE },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Close Live View")
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF1A2232))
                    .padding(10.dp),
            ) {
                when (activeView) {
                    ActiveSpikeView.CAMERA_D -> SpikeDCameraView(
                        captureTrigger = captureTrigger,
                        onResult = { output = it },
                    )
                    ActiveSpikeView.SURFACE_E -> SpikeESurfaceView(
                        activity = activity,
                        onInfo = { output = it },
                    )
                    ActiveSpikeView.NONE -> Text(
                        text = output,
                        color = Color(0xFFEAF1FF),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }
            if (activeView != ActiveSpikeView.NONE) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = output,
                    color = Color(0xFFEAF1FF),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 5,
                )
            }
        }
    }
}

@Composable
private fun SpikeDCameraView(
    captureTrigger: Int,
    onResult: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val imageCaptureRef = remember { mutableStateOf<ImageCapture?>(null) }
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                providerRef.value = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(Config.CAMERA_CAPTURE_MAX_W, Config.CAMERA_CAPTURE_MAX_H),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER,
                        )
                    )
                    .build()
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(resolutionSelector)
                    .build()
                imageCaptureRef.value = capture

                previewView.post {
                    try {
                        provider.unbindAll()
                        val viewPort = previewView.viewPort
                        if (viewPort != null) {
                            val group = UseCaseGroup.Builder()
                                .setViewPort(viewPort)
                                .addUseCase(preview)
                                .addUseCase(capture)
                                .build()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, group)
                        } else {
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture,
                            )
                        }
                    } catch (t: Throwable) {
                        InkLog.e("SpikeD", "Camera bind failed", t)
                        onResult("Spike D bind FAILED: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            } catch (t: Throwable) {
                InkLog.e("SpikeD", "CameraProvider init failed", t)
                onResult("Spike D init FAILED: ${t.javaClass.simpleName}: ${t.message}")
            }
        }, mainExecutor)

        onDispose {
            runCatching { providerRef.value?.unbindAll() }
            captureExecutor.shutdown()
        }
    }

    DisposableEffect(captureTrigger) {
        if (captureTrigger > 0) {
            val capture = imageCaptureRef.value
            if (capture == null) {
                onResult("Spike D: ImageCapture not ready yet.")
            } else {
                capture.takePicture(
                    captureExecutor,
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            try {
                                val bmp = image.toBitmap()
                                val runtime = Runtime.getRuntime()
                                val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)
                                val bmpMb = bmp.allocationByteCount / (1024.0 * 1024.0)
                                val msg = "Spike D Capture OK:\n" +
                                    "Size: ${bmp.width}x${bmp.height} (rot=${image.imageInfo.rotationDegrees})\n" +
                                    "Bitmap: ${"%.1f".format(bmpMb)} MB, Heap used: ${"%.1f".format(usedMb)} MB"
                                InkLog.i("SpikeD", msg.replace("\n", " | "))
                                bmp.recycle()
                                previewView.post {
                                    providerRef.value?.unbindAll()
                                    onResult(msg)
                                }
                            } catch (t: Throwable) {
                                InkLog.e("SpikeD", "toBitmap failed", t)
                                previewView.post {
                                    onResult("Spike D decode FAILED: ${t.javaClass.simpleName}: ${t.message}")
                                }
                            } finally {
                                image.close()
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            InkLog.e("SpikeD", "Capture failed", exception)
                            previewView.post {
                                onResult("Spike D capture FAILED: ${exception.message}")
                            }
                        }
                    },
                )
            }
        }
        onDispose { }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun SpikeESurfaceView(
    activity: ComponentActivity,
    onInfo: (String) -> Unit,
) {
    val running = remember { AtomicBoolean(false) }
    val threadRef = remember { mutableStateOf<Thread?>(null) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        val (maxHz, displayInfo) = SpikeHelpers.describeDisplay(display, activity.window)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                holder.surface.setFrameRate(maxHz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                            }.onFailure {
                                InkLog.w("SpikeE", "setFrameRate failed", it)
                            }
                        }
                        onInfo("Spike E (SurfaceView):\n$displayInfo")
                        running.set(true)
                        val t = Thread({
                            var useHardware = true
                            val timestamps = LongArray(Config.FPS_WINDOW_FRAMES)
                            var idx = 0
                            var count = 0
                            val bgPaint = Paint().apply { color = AndroidColor.rgb(18, 26, 40) }
                            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = AndroidColor.rgb(124, 247, 255)
                                textSize = 42f
                            }
                            while (running.get()) {
                                val canvas: Canvas? = try {
                                    if (useHardware) holder.lockHardwareCanvas() else holder.lockCanvas()
                                } catch (e: Throwable) {
                                    if (useHardware) {
                                        useHardware = false
                                        InkLog.w("SpikeE", "lockHardwareCanvas failed; falling back to lockCanvas", e)
                                        runCatching { holder.lockCanvas() }.getOrNull()
                                    } else {
                                        null
                                    }
                                }
                                if (canvas != null) {
                                    val now = System.nanoTime()
                                    timestamps[idx] = now
                                    idx = (idx + 1) % timestamps.size
                                    if (count < timestamps.size) count++
                                    val fps = if (count >= 2) {
                                        val oldest = timestamps[(idx - count + timestamps.size) % timestamps.size]
                                        val spanSec = (now - oldest) / 1_000_000_000.0
                                        if (spanSec > 0.0) (count - 1) / spanSec else 0.0
                                    } else {
                                        0.0
                                    }
                                    try {
                                        canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), bgPaint)
                                        canvas.drawText(
                                            "FPS: ${"%.1f".format(fps)} (${if (useHardware) "HW" else "SW"})",
                                            36f,
                                            80f,
                                            textPaint,
                                        )
                                        canvas.drawText(
                                            "Max mode Hz: ${"%.1f".format(maxHz)}",
                                            36f,
                                            140f,
                                            textPaint,
                                        )
                                    } finally {
                                        runCatching { holder.unlockCanvasAndPost(canvas) }
                                    }
                                } else {
                                    runCatching { Thread.sleep(4L) }
                                }
                            }
                        }, "InkForge-SpikeE")
                        threadRef.value = t
                        t.start()
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        running.set(false)
                        threadRef.value?.let { thread ->
                            runCatching { thread.join(1_000L) }
                        }
                        threadRef.value = null
                    }
                })
            }
        },
    )

    DisposableEffect(Unit) {
        onDispose {
            running.set(false)
            threadRef.value?.let { thread ->
                runCatching { thread.join(1_000L) }
            }
            threadRef.value = null
        }
    }
}
