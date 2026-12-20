package com.chanakya4code.inkforge.vision

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import com.chanakya4code.inkforge.sensors.AmbientLightManager
import java.util.concurrent.Executors

/**
 * WYSIWYG CameraX capture screen with 16:9 guide, dashed RULES strip, drawing tips (Part D2),
 * live low-light warning (< 40 lux), Photo Picker gallery fallback, and demo sketch loader (Part G1).
 */
@Composable
fun CameraCaptureScreen(
    lightManager: AmbientLightManager,
    statusMessage: String? = null,
    onBitmapCaptured: (bitmap: Bitmap, isDemo: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lux by lightManager.lux.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    val previewView = remember { PreviewView(context) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val imageCaptureRef = remember { mutableStateOf<ImageCapture?>(null) }
    val providerRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { ImageIo.decodeGalleryUri(context, uri) }
                .onSuccess { bmp ->
                    if (bmp != null) {
                        providerRef.value?.unbindAll()
                        onBitmapCaptured(bmp, false)
                    } else {
                        cameraError = "Couldn't read that image."
                    }
                }
                .onFailure {
                    cameraError = if (it is OutOfMemoryError) {
                        "Not enough memory — try a smaller photo."
                    } else {
                        "Couldn't read that image."
                    }
                }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(lightManager) {
        lightManager.start()
        onDispose { lightManager.stop() }
    }

    DisposableEffect(hasCameraPermission, lifecycleOwner) {
        if (hasCameraPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                try {
                    val provider = future.get()
                    providerRef.value = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(Config.CAMERA_CAPTURE_MAX_W, Config.CAMERA_CAPTURE_MAX_H),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER,
                            )
                        )
                        .build()
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(selector)
                        .build()
                    imageCaptureRef.value = capture

                    previewView.post {
                        try {
                            provider.unbindAll()
                            val vp = previewView.viewPort
                            if (vp != null) {
                                val group = UseCaseGroup.Builder()
                                    .setViewPort(vp)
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
                            cameraError = null
                        } catch (t: Throwable) {
                            InkLog.e("Capture", "Camera bind failed", t)
                            cameraError = "Camera is off — pick a photo instead."
                        }
                    }
                } catch (t: Throwable) {
                    InkLog.e("Capture", "CameraProvider init failed", t)
                    cameraError = "Camera is off — pick a photo instead."
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            runCatching { providerRef.value?.unbindAll() }
            captureExecutor.shutdown()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Left: Live preview + 16:9 guide + dashed top RULES strip.
        Box(
            modifier = Modifier
                .weight(0.68f)
                .fillMaxHeight()
                .background(Color(0xFF182032)),
            contentAlignment = Alignment.Center,
        ) {
            if (hasCameraPermission && cameraError == null) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                GuideOverlay(modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = cameraError ?: "Camera is off — pick a photo instead.",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Allow Camera")
                    }
                }
            }

            // Light warning banner if lux < 40.
            val currentLux = lux
            if (currentLux != null && currentLux < Config.LUX_CAPTURE_WARN) {
                Surface(
                    color = Color(0xDD8C2D19),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    Text(
                        text = "Too dark (${"%.0f".format(currentLux)} lux) — add light",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            statusMessage?.let { msg ->
                Surface(
                    color = Color(0xDD8C2D19),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    Text(
                        text = msg,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Right: Drawing tips + capture / gallery / demo buttons.
        Column(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Scan Paper Sketch",
                color = Color(0xFF7CF7FF),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "• White paper, landscape, dark pen.\n" +
                    "• Leave ≥1 cm gap around spring, spikes, lava, coin, goal, hero.\n" +
                    "• Top RULES strip: MOON, ICE, 2X, BOUNCE, STICKY, HEAVY, TINY, GIANT.\n" +
                    "• Colour fallback: Red=LAVA, Green=GOAL, Blue=SPRING, Yellow=COIN.",
                color = Color(0xFFC8D3E8),
                style = MaterialTheme.typography.bodySmall,
            )

            Button(
                enabled = hasCameraPermission && cameraError == null && !isCapturing,
                onClick = {
                    val capture = imageCaptureRef.value ?: return@Button
                    isCapturing = true
                    capture.takePicture(
                        captureExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                try {
                                    val bmp = ImageIo.fromImageProxy(image)
                                    previewView.post {
                                        providerRef.value?.unbindAll()
                                        isCapturing = false
                                        onBitmapCaptured(bmp, false)
                                    }
                                } catch (t: Throwable) {
                                    InkLog.e("Capture", "Image conversion failed", t)
                                    previewView.post {
                                        isCapturing = false
                                        cameraError = if (t is OutOfMemoryError) {
                                            "Not enough memory — try again."
                                        } else {
                                            "Couldn't read that image."
                                        }
                                    }
                                } finally {
                                    image.close()
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                InkLog.e("Capture", "Capture error", exception)
                                previewView.post {
                                    isCapturing = false
                                    cameraError = "Capture failed — try again or pick a photo."
                                }
                            }
                        },
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF5CFF9D),
                    contentColor = Color(0xFF0B1020),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (isCapturing) "Capturing…" else "Capture", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Pick from Gallery", color = Color.White)
            }

            OutlinedButton(
                onClick = {
                    providerRef.value?.unbindAll()
                    onBitmapCaptured(DemoSketchFactory.create(), true)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Load Demo Sketch", color = Color(0xFFFFE066))
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Back", color = Color(0xFFC8D3E8))
            }
        }
    }
}

@Composable
private fun GuideOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val quad = PerspectiveWarper.guideQuad(size.width.toInt(), size.height.toInt())
        val left = quad[0]
        val top = quad[1]
        val right = quad[2]
        val bottom = quad[5]
        val guideW = right - left
        val guideH = bottom - top

        // Dim outside the guide.
        val dim = Color(0x66000000)
        drawRect(dim, Offset(0f, 0f), androidx.compose.ui.geometry.Size(size.width, top))
        drawRect(dim, Offset(0f, bottom), androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
        drawRect(dim, Offset(0f, top), androidx.compose.ui.geometry.Size(left, guideH))
        drawRect(dim, Offset(right, top), androidx.compose.ui.geometry.Size(size.width - right, guideH))

        // Main 16:9 paper guide border.
        drawRect(
            color = Color(0xFF5CFF9D),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(guideW, guideH),
            style = Stroke(width = 4f),
        )

        // Dashed RULES strip along the top 12%.
        val stripBottom = top + guideH * (Config.RULES_STRIP_PX.toFloat() / Config.CANVAS_H)
        val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
        drawLine(
            color = Color(0xFF7CF7FF),
            start = Offset(left, stripBottom),
            end = Offset(right, stripBottom),
            strokeWidth = 3f,
            pathEffect = dash,
        )
    }
}
