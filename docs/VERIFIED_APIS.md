# Verified External APIs

Recorded per Master Blueprint v2 Part C rule 2 (`library | version | symbol | how verified`).

| Library | Version | Symbol / Fact | How Verified |
|---|---|---|---|
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | Maven Central artifact exists (`latest=2.2.1.1`) | Live Maven Central `maven-metadata.xml` |
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | `BodyDef.type`, `position`, `fixedRotation`, `bullet`, `gravityScale` | `javap` on resolved `jbox2d-library-2.2.1.1.jar` + `SpikeAJBox2dTest` |
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | `FixtureDef.shape`, `friction`, `restitution`, `density`, `isSensor` | `javap` on resolved JAR + `SpikeAJBox2dTest` |
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | `Shape.m_radius` (inherited by `CircleShape`), `PolygonShape.setAsBox(float, float, Vec2, float)` | `javap` on resolved JAR + `SpikeAJBox2dTest` |
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | `World(Vec2)`, `step(float, int, int)`, `raycast(RayCastCallback, Vec2, Vec2)`, `setGravity(Vec2)` | `javap` on resolved JAR + `SpikeAJBox2dTest` |
| `org.jbox2d:jbox2d-library` | `2.2.1.1` | `Body.setAwake(boolean)`, `isFixedRotation()`, `isBullet()`, `setGravityScale(float)`, `destroyFixture(Fixture)` | `javap` on resolved JAR + `SpikeAJBox2dTest` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | Latest Google Maven release (`0.20.0`, `0.20.1`, `0.21.0`); pulls `litert-gpu`/`litert-ynnpack` `2.5.0`, `gson:2.14.0`, `kotlin-reflect:2.4.0`, `kotlinx-coroutines-android:1.11.0` | Live Google Maven `maven-metadata.xml` & `.pom` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | Kotlin metadata is `2.4.0` (fails under Kotlin `2.2.10` with max `2.3.0`; compiles cleanly with Kotlin `2.4.21`) | Observed Gradle build failure then `compileDebugKotlin` pass |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `EngineConfig(modelPath, backend, visionBackend, ..., cacheDir, ...)`; `Engine.initialize()`, `isInitialized()`, `createConversation(ConversationConfig)`, `close()` | `javap` on `litertlm-android-0.21.0-api.jar` + compile spike |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `Backend.CPU()`, `Backend.GPU()`, `Backend.NPU(...)` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `ConversationConfig(..., samplerConfig, ..., maxOutputToken, thinkingConfig, ...)` | `javap` on `litertlm-android-0.21.0-api.jar` + compile spike |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `SamplerConfig(topK: Int, topP: Double, temperature: Double, seed: Int)` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `ThinkingConfig(enableThinking: Boolean, thinkingTokenBudget: Int)` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `Contents.of(String)` / `Contents.of(vararg Content)` / `Contents.of(List<Content>)` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `Content.ImageFile(absolutePath: String)`, `Content.ImageBytes(bytes: ByteArray)`, `Content.Text(text: String)` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `Message` has **no `.text` property**; exposes `getContents(): Contents` (`Content.Text.text`), `getChannels(): Map<String, String>`, `getToolCalls()`, `toString()` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `Conversation.sendMessage(Contents)`, `sendMessageAsync(Contents): Flow<Message>`, `cancelProcess()`, `close()` | `javap` on `litertlm-android-0.21.0-api.jar` |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | `ExperimentalFlags.enableSpeculativeDecoding` (Boolean?) | `javap` on `litertlm-android-0.21.0-api.jar` |
| `androidx.camera:camera-{core,camera2,lifecycle,view}` | `1.6.2` | All four artifacts exist at `1.6.2` | Live Google Maven `.pom` checks |
| `androidx.camera:camera-core` | `1.6.2` | `ImageProxy.toBitmap(): Bitmap` (default interface method) | `javap` on `camera-core-1.6.2-api.jar` |
| `androidx.camera:camera-core` | `1.6.2` | `ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size, FALLBACK_RULE_CLOSEST_LOWER))` | `javap` on `camera-core-1.6.2-api.jar` |
| `com.google.mlkit:text-recognition` | `16.0.1` | Latest bundled Latin OCR artifact; depends on `play-services-mlkit-text-recognition:19.0.1` and `text-recognition-bundled-common:17.0.0` | Live Google Maven `maven-metadata.xml` & `.pom` + compile spike |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.13.0` | Latest stable; depends on `kotlin-stdlib:2.4.10` | Live Maven Central `maven-metadata.xml` & `.pom` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-{android,test}` | `1.11.0` | Latest stable (matches `litertlm-android:0.21.0` transitive version) | Live Maven Central `maven-metadata.xml` & `.pom` |
| `androidx.lifecycle:lifecycle-{runtime,viewmodel}-compose` | `2.11.1` | Aligned with template `lifecycleRuntimeKtx = "2.11.1"` | Live Google Maven `maven-metadata.xml` & `.pom` |
| `android.speech.SpeechRecognizer` | SDK 37 (`minSdk 26`) | `isOnDeviceRecognitionAvailable(Context)`, `createOnDeviceSpeechRecognizer(Context)` (API 31+, guarded) | `javap` on `android-37.0/android.jar` (device availability **pending phone**) |
| `android.view.Surface` | SDK 37 (`minSdk 26`) | `setFrameRate(float, int)`, `FRAME_RATE_COMPATIBILITY_DEFAULT` (API 30+, guarded) | `javap` on `android-37.0/android.jar` (device refresh modes **pending phone**) |
| Transitive manifest check | debug build | `transport-backend-cct:2.3.3` injects `INTERNET`; `media3-common:1.9.0`/`transport-runtime:2.2.6` inject `ACCESS_NETWORK_STATE` — stripped with `tools:node="remove"` | `manifest-merger-debug-report.txt` + merged `AndroidManifest.xml` |

## Pending Physical-Device Verification (Part B5)
- `SpeechRecognizer.isOnDeviceRecognitionAvailable` return value on target phone
- `SurfaceHolder.lockHardwareCanvas()` stability vs `lockCanvas()` fallback on target phone
- `Display.getSupportedModes()` and `Surface.setFrameRate()` behavior on target phone
- LiteRT-LM `Backend.GPU()` vs `Backend.CPU()` initialization and real timings with `gemma-4-E2B-it.litertlm`
- CameraX `ViewPort` + `ResolutionStrategy(Size(2560, 1440), FALLBACK_RULE_CLOSEST_LOWER)` actual captured dimensions on target phone
- Tilt sign mapping in `ROTATION_90` and `ROTATION_270` (Phase 1)
