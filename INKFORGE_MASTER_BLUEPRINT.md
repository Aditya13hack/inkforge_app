# InkForge AI — Master Blueprint v2 (Agent-Ready, Verified Against Official Docs)

**Event:** iQOO Builders Cup – India Edition (Round 2 Prototype → Bengaluru Finale)
**Track:** Open Innovation
**App name:** InkForge AI  |  **Package:** `com.chanakya4code.inkforge`
**Cost:** ₹0 — free/open-source stack, fully offline at runtime (no `INTERNET` permission)

**One-line concept:** *Any paper sketch becomes a playable physics game. Software finds the geometry, an on-device vision model labels the doodles, the physics engine builds the level, and you play with tilt, haptics and voice — all offline.*

> **Read this whole file before writing any code.** It is the single source of truth. If something here conflicts with your own assumptions, this file wins. If something here is marked *VERIFY*, verify it (Part C, rule 2) before relying on it.

---

## PART 0 — WHAT CHANGED FROM v1, AND WHY

v1 was a good skeleton. v2 keeps its structure (Parts A–G, phases, anti-hallucination rules, exit checks) and fixes the problems below. Do **not** go back to v1 behaviour.

| # | v1 said | Problem | v2 does |
|---|---|---|---|
| 1 | Multi-core "AI Playtester" is the headline feature | Random bots rarely clear a platformer, so it would flag winnable levels as "UNWINNABLE" live on stage; also not real AI | **Removed** (see Part P). Replaced by a deterministic **Level Validator** + a rule-based **Adaptive Director** |
| 2 | Gemma outputs the whole `LevelBlueprint` including wall coordinates | A 2B vision model cannot output precise geometry; glitchy levels | **CV owns all geometry.** The AI only labels numbered doodles (set-of-mark prompting) and reads rule words. Engine builds the level |
| 3 | Walls from a 40×22 grid of rectangles | Slopes and ramps become huge stair-steps; hand-drawn ramps are the core idea | Fine **4 px occupancy grid → merged rectangles** (invisible stair-steps), visuals use the ink mask itself |
| 4 | ML Kit OCR on the whole sheet, erasing text boxes | OCR on a busy drawing returns garbage and can erase real walls | Rules are written in a reserved **RULES strip** (top 12 %). OCR runs only there; Gemma is a second reader; manual chips are the third |
| 5 | `kotlin.plugin.serialization` pinned to `2.0.21`; LiteRT-LM `0.18.0` | LiteRT-LM AARs carry **Kotlin 2.4 metadata** (official Android docs). A 2.0.x compiler will fail to read it → build break | Use the Kotlin version from the **current Android Studio template** and upgrade if a metadata error appears. Use LiteRT-LM **≥ 0.20.0** |
| 6 | No voice, no rescan | Our agreed plan had a **Voice Game Director** and **Rescan-to-fix** | Added as Phase 4 |
| 7 | No `RECORD_AUDIO` permission | Voice would crash/deny | Added + `<queries>` entry for speech services |
| 8 | `./gradlew` | The team is on Windows; `./gradlew` fails in PowerShell/CMD | Use `.\gradlew.bat` |
| 9 | Sample UI text with fake numbers ("2,140 runs in 2.7 s") | Violates the "no fake telemetry" rule | Removed. All numbers must be measured |
| 10 | Tilt/orientation/coordinate conventions unspecified | Agents guess → sign bugs | Exact conventions in Part E |
| 11 | "3-minute video" | The rules we can verify only say a team video is scored (10 pts) | Check the portal for length/format; do not assume 3 minutes |
| 12 | Colour-temperature sensor idea (earlier chats) | No public Android API for it | **Dropped.** Only `TYPE_LIGHT` is used |

### Feature tiers (build in this order; cut from the bottom)

* **P0 — must ship:** physics game + tilt/tap controls; camera capture; pure-Kotlin vision pipeline; rules strip OCR; colour-code fallback; review screen with manual correction chips; Gemma set-of-mark labelling with fallback; mission text + TTS captions; Level Validator; Phone Power Panel (real numbers).
* **P1 — should ship:** Voice Director (tool-calls to the physics engine); Rescan-to-fix; Adaptive Director (rule-based); hero power from doodle; haptic patterns; ambient-light theme switch; corner-adjust handles.
* **P2 — nice:** procedural sound effects; hero/enemy colourisation; parallax; My Levels (persistence); neon glow polish.
* **Parked (do NOT build now):** Part P.

**Cut order if time runs out (cut first → last):** neon glow polish → parallax → colourisation → My Levels → sound effects → corner-adjust handles → hero power → Adaptive Director → Rescan → Voice Director (keep the typed-command box) → everything else stays.
**Never cut:** Phases 0–3 acceptance checks.

---

## PART A — HUMAN ONE-TIME SETUP (DO THIS FIRST, IN ORDER)

### Step 1: Fresh Android Studio project
1. Open **Android Studio** (latest stable). **New Project → Empty Activity** (Compose; Kotlin).
2. **Name:** `InkForgeAI` · **Package name:** `com.chanakya4code.inkforge` · **Save location:** `D:\inkforge_app` (no spaces) · **Minimum SDK:** API 26 · **Build configuration language:** Kotlin DSL.
3. Finish, wait for Gradle sync `BUILD SUCCESSFUL`. If Wi-Fi times out: *File → Settings → Appearance & Behavior → System Settings → HTTP Proxy → No proxy*, switch to a mobile hotspot, retry.
4. **Do not change the Kotlin/AGP versions the template generated** unless Phase 0 tells you to.

### Step 2: Phone toolchain
1. Phone: *Settings → About phone →* tap **Build number** 7×. *Settings → System → Developer options →* enable **USB debugging** (and **Install via USB** if present).
2. Plug in USB (File transfer), tap **Allow** on the debugging prompt.
3. Run the template (▶). Confirm the default Compose screen opens on the phone.
4. In a terminal run `adb devices` — your phone must be listed as `device`. If `adb` is not found, add `%LOCALAPPDATA%\Android\Sdk\platform-tools` to PATH.

### Step 3: `.gitignore`, Git, GitHub
1. Ensure `.gitignore` contains:
   ```gitignore
   local.properties
   *.litertlm
   *.task
   *.bin
   *.gguf
   *.tflite
   .env
   build/
   .gradle/
   ```
2. Create an empty GitHub repo `InkForgeAI`. In the project terminal:
   ```bash
   git init
   git add .
   git commit -m "Phase 0: fresh InkForgeAI Compose template"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/InkForgeAI.git
   git push -u origin main
   ```

### Step 4: Place this blueprint and open Google Antigravity
1. Save this file as `D:\inkforge_app\INKFORGE_MASTER_BLUEPRINT.md` (next to `app/`). Commit and push it.
2. Make sure the agent can run Gradle (PowerShell):
   ```powershell
   # Use Android Studio's bundled JDK (adjust path if different)
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
   .\gradlew.bat -v
   ```
   `gradlew.bat -v` must print a Gradle version. If it fails, fix this **before** opening the agent.
3. Open `D:\inkforge_app` in **Google Antigravity** (Local mode).

### Step 5: Download and push the on-device model (can happen during Phases 1–2)
The app works without the model (deterministic fallback), but the AI features need it.
1. Hugging Face account → open `litert-community/gemma-4-E2B-it-litert-lm` → accept the Gemma terms.
2. Download `gemma-4-E2B-it.litertlm` (about 2.6 GB). Keep ≥ 6 GB free on the phone.
3. After the app has been installed once, push the model into the app's private external folder (never into `assets/`):
   ```powershell
   adb shell mkdir -p /sdcard/Android/data/com.chanakya4code.inkforge/files/models
   adb push .\gemma-4-E2B-it.litertlm /sdcard/Android/data/com.chanakya4code.inkforge/files/models/gemma-4-E2B-it.litertlm
   adb shell ls -l /sdcard/Android/data/com.chanakya4code.inkforge/files/models/
   ```
   The listing must show a file of roughly 2.6 GB.
4. *Fallback model if E2B is too slow/heavy on your phone:* check `litert-community` on Hugging Face for another **multimodal** `.litertlm` (the LiteRT-LM guide names a Gemma 3n E2B build). Text-only models (e.g. Qwen3-0.6B) cannot read images and are only useful for voice/mission text.

### Step 6: Offline speech pack (for the Voice Director)
On the phone, install the offline English pack in the system speech/Google-app settings (menu names vary by OS version). Then test later in **Airplane mode**. If offline speech is unavailable, the typed-command box is the fallback and the demo must say so honestly.

### Step 7: Collect real test drawings (do this while the agent builds)
Take 5 photos of hand drawings: plain white paper, dark pen, landscape, a RULES strip written along the top (e.g. `MOON`, `ICE`), at least one with red/green/blue colour markers, one deliberately hard, one that is empty. Save them in `D:\inkforge_app\test_photos\` (do not commit private photos). The agent will ask you to copy 2–3 into `app/src/main/assets/samples/`.

---

## PART B — TECH STACK, VERIFIED FACTS AND EXACT BUILD CONFIG

### B1. Stack (all free; runtime fully offline)

| Layer | Library / API | Role | Status |
|---|---|---|---|
| UI | Kotlin, Jetpack Compose, Material 3 | Screens, review overlay, HUD, Power Panel | from template |
| Physics | JBox2D `org.jbox2d:jbox2d-library:2.2.1.1` (pure JVM) | Walls + hero dynamics only | version believed correct → **VERIFY on Maven Central** |
| Renderer | Android `SurfaceView` + hardware canvas | Display-synced rendering | Android SDK |
| Camera | CameraX `1.6.2` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) | Capture with a ViewPort-matched preview | **Verified:** 1.6.2 is a stable release; 1.7.0 stable shipped 18 Nov 2026. Use 1.6.2 unless it fails; all `camera-*` artifacts must share one version |
| Vision | **Pure Kotlin** pixel code + `android.graphics.Matrix.setPolyToPoly` | Warp, ink mask, components, wall rectangles | no OpenCV (decision kept from v1) |
| On-device AI | LiteRT-LM Kotlin API `com.google.ai.edge.litertlm:litertlm-android` | Gemma 4 E2B vision+text on GPU/CPU | **Verified:** official Android docs pin `0.20.0`; use ≥ `0.20.0` (check Google Maven for newer) |
| Model | `gemma-4-E2B-it.litertlm` from `litert-community/gemma-4-E2B-it-litert-lm` | Labels doodles, reads rules, writes mission text, parses voice | **Verified** (2.6 GB; runs on CPU and GPU) |
| OCR | ML Kit `com.google.mlkit:text-recognition:16.0.1` (bundled Latin) | Reads the RULES strip | **Verified** latest bundled Latin artifact; handwriting accuracy is **not guaranteed** |
| JSON / async | `kotlinx-serialization-json`, `kotlinx-coroutines-android` | Contracts, concurrency | **Use current stable versions compatible with your Kotlin; look them up — do not copy v1's 2024 versions blindly** |
| Sensors/OS | `SensorManager`, `Vibrator`, `TextToSpeech`, `SpeechRecognizer`, `BatteryManager`, `PowerManager` | Tilt, light, haptics, voice, telemetry | Android SDK |
| Tests | JUnit4, `kotlinx-coroutines-test` | JVM unit tests | — |

**Not used (decisions):** OpenCV, Hilt/Dagger/Koin, Room, Retrofit/OkHttp, Navigation library, any cloud API, `INTERNET` permission, NPU backend, MediaPipe. If you think you need one, stop and ask the human.

### B2. Verified facts from official docs (do not contradict)

1. **LiteRT-LM Kotlin API** (package `com.google.ai.edge.litertlm`):
   * `EngineConfig(modelPath, backend = Backend.CPU() | Backend.GPU() | Backend.NPU(nativeLibraryDir=…), visionBackend = …, audioBackend = …, cacheDir = …)`.
   * `Engine(config).initialize()` blocks for seconds → **never on the main thread**.
   * `engine.createConversation(ConversationConfig(systemInstruction = Contents.of("…"), samplerConfig = SamplerConfig(topK, topP, temperature), thinkingConfig = ThinkingConfig(enableThinking = false), maxOutputToken = N))`.
   * `conversation.sendMessage(contents): Message` (blocking) and `sendMessageAsync(contents): Flow<Message>`.
   * Multimodal content: `Contents.of(Content.ImageFile(path), Content.Text("…"))`; other variants `ImageBytes`, `AudioBytes`, `AudioFile`. Works only with multimodal models.
   * Thinking can be disabled with `ThinkingConfig(enableThinking = false)` (or `thinkingTokenBudget = 0`). The `thought` channel is separate from the answer.
   * GPU on Android requires two manifest entries (see B4).
   * **Single owner rule:** one single-thread executor owns the `Engine` and every `Conversation` (create, send, cancel, close). `Engine` and `Conversation` are `AutoCloseable`; closing twice throws `IllegalStateException`; close the conversation **before** the engine; never close the engine while a reply is streaming (cancel first); never store the engine if `initialize` threw.
   * The `.litertlm` file lives outside the APK; pass an **absolute path**.
   * Generic Gemma 4 E2B runs on **CPU/GPU**. NPU builds are SoC-specific model files; **do not claim NPU usage** unless a verified NPU build runs (the Power Panel shows the actual backend).
2. **AAR facts:** `litertlm-android` `minSdk` is 24; it carries Kotlin 2.4 metadata. Libraries that cannot read it (older Hilt) fail the build — we use no DI framework.
3. **OpenCV note:** not used. (Maven Central does publish `org.opencv:opencv` for Android, but we deliberately keep pure Kotlin so the pipeline is unit-testable on the JVM.)
4. **Google AI Edge Gallery** (`github.com/google-ai-edge/gallery`) is Apache-2.0 open source and is the official reference app for LiteRT-LM on Android. You may read it to learn integration. If you copy code, keep attribution in `LICENSES.md`.

### B3. Gradle (adapt to the template; versions marked *LOOKUP* must be looked up, not guessed)

Root/`libs.versions.toml` rules:
* Keep the Kotlin and AGP versions the template generated. The `org.jetbrains.kotlin.plugin.serialization` plugin version **must equal the Kotlin plugin version**.
* If Phase 0 compile fails with a message like *"binary version of its metadata is 2.4.0, expected …"*, upgrade the Kotlin Gradle plugin (and the serialization plugin to the same version) to the latest stable, then re-sync.

`app/build.gradle.kts` essentials:
```kotlin
android {
    namespace = "com.chanakya4code.inkforge"
    // compileSdk / targetSdk: keep what the template generated (must be ≥ the newest SDK installed).
    defaultConfig {
        applicationId = "com.chanakya4code.inkforge"
        minSdk = 26                       // runtime-guard every API above 26 (see Part C rule 9)
        ndk { abiFilters += "arm64-v8a" } // iQOO phones are arm64; keeps the APK smaller
    }
    packaging { jniLibs { useLegacyPackaging = false } }
}

dependencies {
    // CameraX (all four must share one version)
    val cameraxVersion = "1.6.2"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    implementation("org.jbox2d:jbox2d-library:2.2.1.1")                       // VERIFY on Maven Central
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.0")      // or newer from Google Maven
    implementation("com.google.mlkit:text-recognition:16.0.1")                 // bundled Latin OCR

    // LOOKUP current stable, compatible with your Kotlin version:
    // implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:<LOOKUP>")
    // implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:<LOOKUP>")
    // androidx lifecycle-viewmodel-compose / lifecycle-runtime-compose: use template/BOM-aligned versions

    testImplementation("junit:junit:4.13.2")
    // testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:<same as coroutines>")
}
```
Do not add any other dependency without asking the human.

### B4. `AndroidManifest.xml` (exact requirements)

```xml
<uses-permission android:name="android.permission.CAMERA"/>
<uses-permission android:name="android.permission.VIBRATE"/>
<uses-permission android:name="android.permission.RECORD_AUDIO"/>
<!-- Deliberately NO INTERNET permission: the app physically cannot use the network. -->

<uses-feature android:name="android.hardware.camera" android:required="false"/>

<queries>
    <intent><action android:name="android.speech.RecognitionService"/></intent>
</queries>

<application ...>
    <!-- Required by LiteRT-LM GPU backend on Android -->
    <uses-native-library android:name="libvndksupport.so" android:required="false"/>
    <uses-native-library android:name="libOpenCL.so" android:required="false"/>

    <activity android:name=".MainActivity"
              android:exported="true"
              android:screenOrientation="sensorLandscape"
              android:configChanges="orientation|screenSize|screenLayout|keyboardHidden|smallestScreenSize"/>
</application>
```
`sensorLandscape` allows both landscape rotations; tilt mapping handles both (Part E4). The activity must survive rotation without recreating the engine or the game (the engine holder is an application-scoped singleton).

### B5. Known-uncertain items (agent must verify, then record in `docs/VERIFIED_APIS.md`)

* Exact JBox2D 2.2.1.1 member names (`BodyDef.bullet`, `fixedRotation`, `FixtureDef.isSensor`, `CircleShape.m_radius`, `PolygonShape.setAsBox(hx, hy, center, angle)`, `World.raycast`, `Body.setAwake`). Compile and read the sources JAR; do not guess.
* Whether `Message` exposes `.text` or you must use `toString()` to read the reply (the LiteRT-LM guide uses both forms in different examples).
* Exact `Content.ImageFile` / `Content.ImageBytes` constructor signatures.
* `SpeechRecognizer.isOnDeviceRecognitionAvailable` / `createOnDeviceSpeechRecognizer` availability on the target phone (API 31+, guarded).
* CameraX `ResolutionSelector` / `ResolutionStrategy` constructor details for capping capture resolution.
* Whether `lockHardwareCanvas()` works reliably on the target phone's `SurfaceView` (fallback: `lockCanvas()`).
* Actual refresh rates exposed by the phone (`Display.getSupportedModes()`); never hard-code 165.

> *Facts about the iQOO 16 come from press/spec pages (Snapdragon 8 Elite Extreme Gen 6, 165 Hz display, triple 50 MP cameras, 12 GB base RAM in India). The app must **read capabilities at runtime** and never assume them.*

---

## PART C — STRICT ENGINEERING RULES FOR THE AI AGENT (RE-READ EVERY TURN)

1. **ONE PHASE AT A TIME.** Execute Phase 0 → 1 → 2 → 3 → 4 → 5 (Part K). After each phase run `.\gradlew.bat testDebugUnitTest assembleDebug`, commit (`git commit -m "Phase N: …"`), update `docs/PROGRESS.md`, and report. Never start the next phase while the current exit check fails.
2. **EVIDENCE BEFORE API USE.** Never invent a class, method, Maven coordinate or manifest entry. For every external API: (a) use the verified facts in Part B; otherwise (b) read the official docs or the library's sources JAR, or write a 10-line compile spike; then (c) record it in `docs/VERIFIED_APIS.md` as `library | version | symbol | how verified`. If you cannot verify it, implement the fallback path and tell the human.
3. **ALLOWED DEPENDENCIES ONLY** (Part B1). No new library, no NDK/C++, no cloud call, no `INTERNET` permission without human approval.
4. **AI PROPOSES, ENGINE DECIDES.** Model output is untrusted text: extract JSON → parse → validate enums → clamp numbers → check ids → only then apply. The model never emits coordinates or physics constants.
5. **EVERY AI FEATURE HAS A DETERMINISTIC FALLBACK** that works with the model file absent, slow, out of memory, or returning garbage. Fallback is silent to gameplay but visible in the status chip ("AI: unavailable — using rules").
6. **THREADING CONTRACT.** (a) LiteRT-LM: one single-thread executor owns Engine+Conversations. (b) JBox2D `World`: touched only by the game/render thread. (c) Other threads talk to the game thread only through a thread-safe **command queue** and `@Volatile` input fields. (d) Never block the main thread > 16 ms; no image processing in composables. (e) CV pipeline runs on `Dispatchers.Default`; file IO on `Dispatchers.IO`.
7. **MEMORY SAFETY.** Cap camera capture resolution (≈ 2560×1440, never the full 50 MP); decode gallery images with `inSampleSize`; work at 1280×720; unbind CameraX (`cameraProvider.unbindAll()`) and drop big bitmaps before AI inference; send ≤ 768 px long side to the model; catch `OutOfMemoryError` around pipeline/AI and show a friendly message.
8. **NO FAKE NUMBERS, NO FAKE RESULTS.** Every value in the Phone Power Panel (FPS, refresh rate, AI ms, battery, temperature, thermal status, backend) must come from real measurements. Demo mode (generated sample sketch) must be labelled "Demo sketch".
9. **API-LEVEL GUARDS.** `minSdk = 26`. Anything newer is runtime-guarded with `Build.VERSION.SDK_INT` and has a fallback: `Surface.setFrameRate` (30), haptic primitives (30), `VibratorManager` (31), on-device `SpeechRecognizer` (31), thermal status (29).
10. **HONEST LABELS.** UI and docs say "Adaptive Director (rule-based)" — never "learns your playstyle". Say "AI labels doodles on-device (GPU/CPU)" — never "NPU" unless verified. Say "up to <measured> Hz" — never "165 FPS" unless measured.
11. **BRANDING.** No iQOO/vivo logos, trademarks or device images in the app. (Mentioning the event name in documentation is fine.)
12. **CODE QUALITY.** Small files and functions; KDoc on public APIs; no `TODO` in shipped paths; no dead code; no magic numbers (use `Config.kt`); structured logging with tag `InkForge`; every pure function has a JVM unit test.
13. **WHEN BLOCKED, ASK.** If a decision needs external info (device, file, permission, account), stop and ask the human a specific question. Do not improvise major decisions.
14. **GIT HYGIENE.** Never commit models, `local.properties`, keys, or private photos.
15. **REPORT FORMAT** after every phase: (a) files created/changed, (b) commands run + results, (c) tests passed/failed (counts), (d) what the human must test on the phone, (e) deviations from this blueprint and why, (f) open issues.

---

## PART D — PRODUCT SPEC (WHAT THE APP DOES)

### D1. User journey
1. **Home** → *Scan Paper*, *Play Demo Sketch*, *Settings*, *Debug* (debug build only).
2. **Capture** → camera preview with a 16:9 guide and a dashed **RULES strip** along the top 12 %. User fits the paper to the guide and taps *Capture*. Alternatives: *Pick from gallery*, *Load demo sketch*.
3. **Processing** → shows live steps: Straighten → Find ink → Find doodles → AI reading (or "Rules only") → Build level. Cancel allowed.
4. **Review ("Compile & Verify")** → the straightened sheet with numbered boxes over each doodle, each box labelled with its type (WALL/SPRING/…). Tap a box to cycle its type. Rule chips (MOON_GRAVITY, ICE_FLOOR, …) are toggles. Theme and hero-power selectors. A **Validator banner** lists problems. *PLAY* starts the game.
5. **Play** → landscape, immersive. Tilt to run, tap to jump. HUD: coins, deaths, pause, mic (voice), rescan, Power Panel toggle, captions of the Game Master.
6. **Result** → Won/Lost summary (time, deaths, coins) → *Play again*, *Rescan to fix*, *New sketch*.

### D2. How a user must draw (this text is also shown in-app on the Capture screen)
* Plain **white paper**, landscape, **dark pen or marker**. Lined paper works only best-effort.
* **Ground, ramps, walls and platforms:** just draw lines. Any slope works.
* **Objects** (spring, spikes, lava, coin, goal flag/star, enemy monster, the hero doodle): draw them as **separate doodles with a small gap (≥ 1 cm) from other lines**. Touching doodles merge into the wall network and are treated as walls.
* **Rules:** write block capitals **inside the top strip only**: `MOON`, `ICE`, `2X`, `BOUNCE`, `STICKY`, `HEAVY`, `TINY`, `GIANT`.
* **Colour fallback (always works, even without AI):** red = LAVA, green = GOAL, blue = SPRING, yellow = COIN.
* Good light, no hard shadows, whole sheet inside the guide.

### D3. Controls
* **Run:** rotate the phone like a steering wheel — **clockwise = move right**. Dead zone and sensitivity in Settings; *Invert tilt* toggle; *Zero* button captures the neutral pose.
* **Jump:** tap anywhere (or the on-screen jump button). **Power** (double jump / dash / glide) uses the same button while in the air.
* **Touch fallback:** on-screen ◀ ▶ buttons (Settings toggle, auto-on if no gravity/accelerometer sensor).
* **Voice:** hold the mic button → speak → release. Typed-command box as fallback.

### D4. Vocabulary (exact enums — copy these into Kotlin)

**ObjectType:** `WALL, SPRING, SPIKE, LAVA, COIN, GOAL, HERO, ENEMY, ICE_PAD, FAN_UP`

| Type | Looks like (hint for AI) | Behaviour |
|---|---|---|
| WALL | anything else; lines, platforms, scribbles | solid |
| SPRING | coil / zigzag spring | bounce impulse when hero lands on it |
| SPIKE | row of sharp triangles | kills hero on overlap |
| LAVA | wavy flames / fire blob / waves | kills hero on overlap |
| COIN | small circle or star collectable | +1 coin, haptic tick |
| GOAL | flag, big star, door | win on overlap |
| HERO | the character (max 1) | spawn point + sprite |
| ENEMY | creature/monster | patrols; stomp from above kills it; side contact kills hero |
| ICE_PAD | snowflake / ice crystals | zone: ICE surface while hero is on it |
| FAN_UP | fan / upward arrows | zone: upward acceleration |

**Rule:** `MOON_GRAVITY, HEAVY_GRAVITY, ICE_FLOOR, STICKY_FLOOR, BOUNCY, DOUBLE_SPEED, TINY_HERO, GIANT_HERO`
**HeroPower:** `NONE, DOUBLE_JUMP, DASH, LOW_GRAVITY_GLIDE`
**Theme:** `PAPER_DAY, NEON_NIGHT`
**Surface:** `NORMAL, ICE, STICKY`
**LabelSource:** `AI, COLOR, USER, DEFAULT`

**Handwriting keyword mapping** (after OCR: uppercase, remove spaces/punctuation except digits; match by *contains*):

| Keywords | Rule |
|---|---|
| `MOON`, `SPACE`, `LOWGRAV` | MOON_GRAVITY |
| `HEAVY`, `JUPITER` | HEAVY_GRAVITY |
| `ICE`, `SLIP` | ICE_FLOOR |
| `STICKY`, `MUD`, `GLUE` | STICKY_FLOOR |
| `BOUNCE`, `BOUNCY`, `RUBBER` | BOUNCY |
| `2X`, `FAST`, `TURBO`, `SPEED` | DOUBLE_SPEED |
| `TINY`, `MINI`, `SMALL` | TINY_HERO |
| `GIANT`, `BIG`, `HUGE` | GIANT_HERO |

Conflicting pairs (MOON vs HEAVY, ICE vs STICKY, TINY vs GIANT): keep the one read first (left-to-right), show a warning chip.

### D5. Voice commands (examples the Director must handle)
"Switch to moon gravity", "make the floor icy", "flip gravity", "spawn two fast enemies", "make me tiny", "night mode", "double speed", "back to normal". Unknown commands → caption "I didn't catch that" and nothing changes.

---

## PART E — ARCHITECTURE, CONVENTIONS AND CONSTANTS

### E1. Package structure (`app/src/main/java/com/chanakya4code/inkforge/`)
```text
├── MainActivity.kt                 // single Activity; immersive on Play; state-based navigation
├── InkForgeApp.kt                  // Application: singletons (AiEngineHolder, Telemetry), model warm-up after first frame
├── core/
│   ├── Config.kt                   // ALL constants (E4)
│   ├── Result.kt                   // sealed AiResult / ValidationIssue helpers
│   ├── TelemetryMonitor.kt         // real FPS, refresh Hz, AI ms, battery %, temp, thermal, heap
│   ├── HapticsManager.kt
│   ├── SoundManager.kt             // P2: procedural SFX
│   └── Log.kt
├── domain/
│   ├── Enums.kt                    // ObjectType, Rule, HeroPower, Theme, Surface, LabelSource
│   ├── LevelBlueprint.kt           // @Serializable blueprint (F1)
│   ├── AiContracts.kt              // AiSketchReading, VoiceCommand, MissionText (F2–F4)
│   ├── ValidationIssue.kt
│   └── GameState.kt
├── vision/
│   ├── CameraCaptureScreen.kt
│   ├── ImageIo.kt                  // decode/orient/downscale; ImageProxy→Bitmap
│   ├── PerspectiveWarper.kt        // Matrix.setPolyToPoly → 1280×720
│   ├── InkMasker.kt                // gray, block-max background, ink + colour masks (pure IntArray)
│   ├── ConnectedComponents.kt      // 8-connectivity union-find + stats
│   ├── CandidateFinder.kt          // choose doodle candidates, colour typing
│   ├── WallRectBuilder.kt          // 4 px grid → dilate → merged rectangles
│   ├── SpawnFinder.kt
│   ├── SpriteCutter.kt             // hero/enemy crop → transparent PNG (+P2 colourise)
│   ├── OcrRuleReader.kt            // ML Kit on the RULES strip
│   ├── RuleKeywordMapper.kt
│   ├── LevelAnalyzer.kt            // analyze(bitmap) → AnalysisResult   (slow part)
│   ├── LevelBuilder.kt             // build(analysis, labels, rules) → LevelBlueprint (fast part)
│   ├── LevelValidator.kt
│   ├── SetOfMarkOverlay.kt         // draws numbered boxes for the AI image
│   └── DemoSketchFactory.kt        // generates a synthetic demo/test sketch Bitmap
├── ai/
│   ├── SketchAiCompiler.kt         // interface (H1)
│   ├── LiteRtEngineHolder.kt       // single-thread owner of Engine (H2)
│   ├── LiteRtGemmaCompiler.kt
│   ├── FallbackRuleCompiler.kt
│   ├── Prompts.kt                  // exact prompt strings (H4)
│   ├── AiJsonParser.kt             // extract → parse → validate (H5)
│   ├── MissionComposer.kt          // LLM text or template
│   ├── VoiceInput.kt               // SpeechRecognizer wrapper
│   ├── VoiceKeywordParser.kt       // deterministic fallback
│   └── GameMasterVoice.kt          // TextToSpeech + always-on captions
├── game/
│   ├── CoordinateMapper.kt         // E3 conversions
│   ├── JBox2dWorldBuilder.kt       // blueprint → World (walls + hero)
│   ├── HeroController.kt           // run/jump/powers/surfaces
│   ├── TriggerSystem.kt            // coins, hazards, springs, goal, zones (own overlap tests)
│   ├── EnemySystem.kt              // raycast patrol actors
│   ├── GameEngine.kt               // fixed-step loop, command queue, state machine
│   ├── GameCommand.kt              // SetGravity, SetSurface, SpawnEnemies, ScaleHero, SetTheme, SetSpeed
│   ├── AdaptiveDirector.kt         // rule-based (I8)
│   ├── GameSurfaceView.kt          // render thread
│   ├── Renderer.kt                 // layers, themes, particles
│   └── SampleLevels.kt             // hard-coded blueprints for Phase 1
├── sensors/
│   ├── TiltSensorManager.kt
│   └── AmbientLightManager.kt
└── ui/
    ├── HomeScreen.kt, SettingsScreen.kt, ProcessingScreen.kt
    ├── CompileVerifyScreen.kt, GamePlayScreen.kt, ResultScreen.kt
    ├── PipelineDebugScreen.kt      // shows every pipeline stage + timings (debug)
    └── components/PhonePowerPanel.kt, StatusChip.kt, TypeChip.kt
```

### E2. Threads
| Thread | Owns |
|---|---|
| Main | Compose UI, permissions, navigation |
| Game/render thread (one per `GameSurfaceView`) | JBox2D `World`, game state, rendering, fixed-step loop |
| AI executor (single thread) | LiteRT-LM `Engine` + every `Conversation` |
| `Dispatchers.Default` | CV pipeline (analyze/build), validation |
| `Dispatchers.IO` | file read/write, model path checks |

Cross-thread rules: input (tilt, jump) → `@Volatile` fields; commands (voice tool-calls, rescan hero respawn) → `ConcurrentLinkedQueue<GameCommand>` drained at the start of each frame; game state to UI → `StateFlow` updated ≤ 10 Hz.

### E3. Coordinate systems and conversions (exact)

* **Canvas pixels (CS):** the straightened sheet, 1280×720, origin top-left, x→right, y→down.
* **Normalized (N):** `u = px / 1280`, `v = py / 720`, both 0..1, **y down**. All blueprint rectangles are `NRect(cx, cy, w, h)` in N with **centre** + size.
* **World meters (WS):** JBox2D, origin bottom-left, y **up**, size 16 m × 9 m (80 px = 1 m).
  `x_m = u * 16`, `y_m = (1 - v) * 9`, `w_m = w * 16`, `h_m = h * 9`.
* **Screen pixels:** render the 16:9 world scaled to fit the screen height, centred; side bars get the theme background. `scale = min(screenW/16, screenH/9)`.

Provide `CoordinateMapper` with pure functions and unit tests for round-trips.

### E4. Tilt mapping (exact; verify on device)
Use `Sensor.TYPE_GRAVITY` if present, else low-passed `TYPE_ACCELEROMETER` (both read +9.8 on the axis pointing up when at rest). With `Display.rotation`:
* `ROTATION_90`: `tilt = +ay`
* `ROTATION_270`: `tilt = -ay`
Then `tilt = clamp((value - baseline) / (9.81 * sin(25°)), -1, 1)`, dead zone 0.08, low-pass α = 0.25, multiply by Settings sensitivity, flip sign if *Invert tilt*. **Acceptance test on the phone:** rotating the phone clockwise (like turning a steering wheel right) moves the hero right in both landscape orientations. If not, fix the sign mapping and record it in `docs/VERIFIED_APIS.md`.

### E5. `Config.kt` constants (single source of truth)

```text
// Canvas / world
CANVAS_W=1280  CANVAS_H=720  WORLD_W_M=16f  WORLD_H_M=9f  PX_PER_M=80f
RULES_STRIP_PX=86  EDGE_MARGIN_PX=8
// Vision
BLOCKMAX_BLOCK_PX=40  INK_RATIO=0.80f  COLOR_SAT_MIN=0.45f  COLOR_VAL_MIN=0.25f
MIN_BLOB_AREA_PX=30
CANDIDATE_MIN_AREA_PX=300  CANDIDATE_MIN_SIDE_PX=18  CANDIDATE_MAX_W_PX=320  CANDIDATE_MAX_H_PX=324  MAX_CANDIDATES=12
WALL_CELL_PX=4  WALL_CELL_INK_MIN=4  WALL_DILATE_CELLS=1  MAX_WALL_RECTS=5000
// AI
AI_IMAGE_LONG_SIDE=768  AI_CONFIDENCE_MIN=0.45f  AI_MAX_OUTPUT_TOKENS=400
AI_SKETCH_TIMEOUT_MS=20000  AI_VOICE_TIMEOUT_MS=6000  AI_MISSION_TIMEOUT_MS=6000
AI_TEMPERATURE=0.2  AI_TOP_K=10  AI_TOP_P=0.9
// Physics
PHYSICS_DT=1/120f  VEL_ITERS=8  POS_ITERS=3  MAX_STEPS_PER_FRAME=6
HERO_RADIUS_M=0.32f  TINY_SCALE=0.6f  GIANT_SCALE=1.6f
GRAVITY_DEFAULT=14f  GRAVITY_MOON=3.5f  GRAVITY_HEAVY=24f  GRAVITY_MIN=2.5f  GRAVITY_MAX=25f
JUMP_HEIGHT_BASE_M=1.8f  JUMP_HEIGHT_MAX_M=4.5f        // jumpHeight = clamp(1.8*sqrt(14/g), 1.8, 4.5); jumpSpeed = sqrt(2*g*jumpHeight)
SPRING_HEIGHT_BASE_M=4.0f  SPRING_HEIGHT_MAX_M=8.0f    // same scaling rule
RUN_SPEED=5.5f  SPEED_MULT_DOUBLE=1.6f
GROUND_ACCEL=40f  AIR_ACCEL=20f  IDLE_BRAKE=30f  ICE_ACCEL=4f  ICE_BRAKE=0.8f  STICKY_ACCEL=25f  STICKY_SPEED_MULT=0.6f
COYOTE_S=0.10f  JUMP_BUFFER_S=0.12f
DASH_SPEED=9f  DASH_TIME_S=0.18f  DASH_COOLDOWN_S=1.0f  GLIDE_GRAVITY_SCALE=0.25f
ENEMY_SIZE_M=0.6f  ENEMY_SLOW=1.0f  ENEMY_NORMAL=1.6f  ENEMY_FAST=2.6f
HAZARD_SHRINK=0.12f  PIT_MARGIN_M=2f  RESPAWN_DELAY_S=0.6f  INVULN_S=1.0f
RESTITUTION_BOUNCY=0.85f  RESTITUTION_MAX=0.95f  FAN_ACCEL=22f
// Input / sensors
TILT_DEADZONE=0.08f  TILT_FULL_ANGLE_DEG=25f  TILT_LOWPASS=0.25f
LUX_NIGHT=60f  LUX_DAY=120f  LUX_HOLD_MS=1000
HAPTIC_MIN_INTERVAL_MS=60
// Telemetry
TELEMETRY_PERIOD_MS=1000  FPS_WINDOW_FRAMES=60
```
Tuning is allowed **only** by editing this file and noting the change in `docs/PROGRESS.md`.

---

## PART F — DATA CONTRACTS (STRICT)

Two JSON worlds exist and must never be mixed:
* **Internal blueprint JSON** (saved to disk, built only by the engine) — camelCase.
* **AI-facing JSON** (what the model outputs) — snake_case, tiny, **no coordinates**.

Use `Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }` for AI-facing parsing and `Json { prettyPrint = false; encodeDefaults = true }` for saving.

### F1. `LevelBlueprint` (engine-built)

```kotlin
@Serializable data class NRect(val cx: Float, val cy: Float, val w: Float, val h: Float) // normalized, y DOWN, centre+size

@Serializable data class LevelObject(
    val id: Int, val type: ObjectType, val rect: NRect,
    val confidence: Float = 1f, val source: LabelSource)

@Serializable data class HeroSpec(val x: Float, val y: Float,           // normalized centre
                                  val power: HeroPower = HeroPower.NONE,
                                  val spriteFile: String? = null)

@Serializable data class PhysicsSpec(
    val gravityY: Float = Config.GRAVITY_DEFAULT,      // magnitude, clamped [2.5, 25]
    val speedMultiplier: Float = 1f,                   // 1.0 or 1.6
    val restitution: Float = 0f,                       // wall restitution, clamped [0, 0.95]
    val surface: Surface = Surface.NORMAL,
    val heroScale: Float = 1f)                         // 0.6 / 1.0 / 1.6

@Serializable data class CompileStats(
    val inkRatio: Float, val blobCount: Int, val candidateCount: Int, val wallRectCount: Int,
    val cvMs: Long, val aiMs: Long?, val aiUsed: Boolean, val rulesSource: String)

@Serializable data class LevelBlueprint(
    val schemaVersion: Int = 2,
    val id: String, val createdAtMs: Long,
    val missionTitle: String, val missionIntro: String,
    val theme: Theme, val physics: PhysicsSpec,
    val hero: HeroSpec, val goal: NRect?,
    val objects: List<LevelObject>,        // everything except walls and hero
    val wallRects: List<NRect>,            // merged occupancy rectangles (thousands possible)
    val rules: List<Rule>, val stats: CompileStats)
```
Example (abridged): `{"schemaVersion":2,"id":"…","missionTitle":"Moon Crater Dash","theme":"PAPER_DAY","physics":{"gravityY":3.5,…},"hero":{"x":0.12,"y":0.74,"power":"NONE"},"goal":{"cx":0.9,"cy":0.7,"w":0.05,"h":0.09},"objects":[{"id":2,"type":"LAVA","rect":{…},"confidence":1.0,"source":"COLOR"}],"wallRects":[{…}],"rules":["MOON_GRAVITY"],"stats":{…}}`

### F2. `AiSketchReading` (model output — the ONLY thing the vision model produces)

```kotlin
@Serializable data class AiLabel(val id: Int, val type: String, val confidence: Float? = null)
@Serializable data class AiSketchReading(
    val objects: List<AiLabel> = emptyList(),
    val rules: List<String> = emptyList(),
    @SerialName("hero_power") val heroPower: String? = null,
    val theme: String? = null)
```
Example valid output: `{"objects":[{"id":1,"type":"HERO","confidence":0.9},{"id":2,"type":"SPRING","confidence":0.8},{"id":3,"type":"WALL","confidence":0.7}],"rules":["MOON_GRAVITY"],"hero_power":"DOUBLE_JUMP","theme":"PAPER_DAY"}`

**Validation (`AiJsonParser.validate`) — all of these, in this order:**
1. `id` must be one of the candidate ids; duplicates → keep highest confidence; others dropped.
2. `type` parsed with a *safe* enum parser (case-insensitive, trims, accepts spaces/hyphens as underscore). Unknown → treated as `WALL`.
3. Missing confidence → `0.6`. Clamp to 0..1. If `< AI_CONFIDENCE_MIN` → `WALL`.
4. At most **one** `HERO` and **one** `GOAL` (keep highest confidence; extras → `WALL`, add warning `W_MULTIPLE_HEROES` / `W_MULTIPLE_GOALS`).
5. `rules`: safe-parse each to `Rule`, drop unknown, de-duplicate, resolve conflicts (D4).
6. `hero_power`: safe-parse; unknown → `NONE`; ignored if there is no HERO.
7. `theme`: safe-parse; unknown → `null` (light sensor decides).

### F3. `VoiceCommand` (model output for voice; flat args)

```kotlin
@Serializable data class RawToolCall(
    val tool: String, val preset: String? = null, val surface: String? = null,
    val count: Int? = null, val speed: String? = null, val size: String? = null,
    val theme: String? = null, val multiplier: String? = null)
@Serializable data class RawVoiceCommand(val calls: List<RawToolCall> = emptyList())
```
**Tool table (only these exist):**

| tool | args | engine effect |
|---|---|---|
| `set_gravity` | `preset`: `MOON`\|`EARTH`\|`HEAVY`\|`FLIP` | set gravity magnitude (3.5 / 14 / 24) or toggle sign |
| `set_surface` | `surface`: `NORMAL`\|`ICE`\|`STICKY` | surface mode |
| `spawn_enemies` | `count` 1..3, `speed`: `SLOW`\|`NORMAL`\|`FAST` | spawn enemies on ground near the hero |
| `scale_hero` | `size`: `TINY`\|`NORMAL`\|`GIANT` | hero radius ×0.6 / 1 / 1.6 |
| `set_theme` | `theme`: `PAPER_DAY`\|`NEON_NIGHT` | theme |
| `set_speed` | `multiplier`: `NORMAL`\|`DOUBLE` | run speed ×1 / ×1.6 |

Validation: unknown tool → dropped; arg enums safe-parsed (invalid → call dropped); `count` clamped 1..3; **max 3 calls per command**; empty → "I didn't catch that".

### F4. `MissionText`
`{"title":"…","intro":"…"}` → sanitise (strip quotes/newlines/markdown), `title ≤ 40 chars`, `intro ≤ 120 chars`. Failure → template from `MissionComposer` (e.g. `"<Theme adjective> <Noun> Run"` + `"Reach the goal. <N> coins to grab."`).

### F5. Validation issues (`LevelValidator`)

| Code | Severity | Meaning | Reaction |
|---|---|---|---|
| E_NO_INK | error | almost no ink found | "No drawing found — use a dark pen / better light" |
| E_TOO_MUCH_INK | error | ink ratio > 35 % or walls > MAX rects | "Too much ink — is the paper filling the frame?" |
| E_NO_GROUND | error | no wall under any spawn candidate | block Play, suggest redraw |
| E_SPAWN_BLOCKED | error | spawn overlaps walls and nudging up ≤ 2 m failed | block Play |
| W_NO_GOAL | warning | no GOAL | Review shows "Tap the sheet to place the goal" |
| W_GOAL_BLOCKED | warning | goal rect overlaps solid wall | auto-nudge up ≤ 1 m else warn |
| W_MULTIPLE_HEROES / W_MULTIPLE_GOALS | warning | extras demoted to WALL | info |
| W_RULE_CONFLICT | warning | conflicting rules | info chip |
| W_AI_UNAVAILABLE | info | AI skipped | status chip |
| W_NO_HERO_DOODLE | info | default spawn + default sprite used | info |

`PLAY` is enabled iff there are no errors. Validation is purely deterministic (no AI, no random).

### F6. Persistence (P2 "My Levels")
`filesDir/levels/<id>/level.json`, `thumb.jpg` (≤ 320 px), `hero.png`, `source.jpg` (the straightened sheet, quality 85). Autosave on entering Play. List screen sorted by `createdAtMs` desc. Deleting removes the folder.

---

## PART G — VISION PIPELINE SPEC (PURE KOTLIN, DETERMINISTIC)

The pipeline is split in two so the review screen can edit labels instantly:
* `LevelAnalyzer.analyze(bitmap, quad) → AnalysisResult` (slow: ≤ ~1.2 s target at 1280×720).
* `LevelBuilder.build(analysis, labels, rules, theme, heroPower, mission) → LevelBlueprint` (fast: ≤ ~300 ms).

`AnalysisResult` holds: `warped: Bitmap` (1280×720 ARGB), `labels: IntArray` (blob id per pixel, 0 = none), `blobs: List<Blob>`, `candidates: List<Candidate>`, `colorObjects: List<ColorObject>`, `stripBitmap`, `inkRatio`, `timingsMs`.
Core math functions operate on `IntArray`/`ByteArray` so they run in **plain JVM unit tests** (no Android classes).

### G1. Getting the bitmap
* **Camera:** `ImageCapture.takePicture(executor, OnImageCapturedCallback)` → `ImageProxy` → `toBitmap()` (VERIFY availability in CameraX 1.6.2; else convert JPEG plane) → rotate by `imageInfo.rotationDegrees` → `image.close()` → **then** `cameraProvider.unbindAll()`.
* **Gallery:** Photo Picker (`ActivityResultContracts.PickVisualMedia`, no storage permission). Decode with `ImageDecoder` on API ≥ 28 (applies EXIF) else `BitmapFactory` with `inSampleSize` + `android.media.ExifInterface`. Long side ≤ 2048.
* **Demo:** `DemoSketchFactory.create(): Bitmap` draws a synthetic sheet with Android `Canvas` (ground, ramp, pit with red lava, green flag, blue pad, yellow coins, a hero stick figure drawn separately, and block-capital `MOON` in the strip).
* If height > width, rotate 90° so the sheet is landscape.

**CameraX setup (WYSIWYG capture):** `PreviewView` + `Preview` + `ImageCapture` bound together in one `UseCaseGroup` with `setViewPort(previewView.viewPort)` so the captured image equals what the preview shows. `ImageCapture` uses `CAPTURE_MODE_MINIMIZE_LATENCY` and a `ResolutionSelector` capping the long side near 2560 px with a "closest lower" fallback (VERIFY the exact API). The 16:9 guide rectangle is computed in image pixels: `guideH = 0.88 * imageH; guideW = guideH * 16/9` (clamped to `imageW`), centred. **The paper must fill the whole guide; everything outside the guide is ignored.** Capture screen must also show tips from D2 and a live **light warning** from `TYPE_LIGHT` ("Too dark — add light") if lux < 40.

### G2. Straighten (`PerspectiveWarper`)
Source quad = guide corners (TL, TR, BR, BL) in captured-image pixels; **P1:** four draggable handles let the user move them onto the paper corners. Destination quad = `(0,0), (1280,0), (1280,720), (0,720)`.
```kotlin
val m = Matrix(); m.setPolyToPoly(src /*8 floats*/, 0, dst /*8 floats*/, 0, 4)
val out = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
Canvas(out).drawBitmap(source, m, Paint(Paint.FILTER_BITMAP_FLAG))
```
Order of corners is always TL, TR, BR, BL. Reject degenerate quads (area < 25 % of the image).

### G3. Gray and HSV
`gray = (299*R + 587*G + 114*B) / 1000` (Int 0..255). HSV: `V = max/255`, `S = (max-min)/max` (0 if max = 0), hue in degrees. Colour class by hue: `RED [345,360)∪[0,15)`, `YELLOW [40,70]`, `GREEN [85,170]`, `BLUE [190,260]`, else `NONE`.

### G4. Paper-brightness field (handles uneven light and big ink fills)
Do **not** use a local-mean adaptive threshold (it hollows out filled shapes). Use a block-max paper estimate:
1. Block grid `32 × 18` (`BLOCKMAX_BLOCK_PX = 40`). `blockMax[by][bx] = max(gray)` inside the block.
2. Smooth with one 3×3 box average over `blockMax`.
3. Bilinearly interpolate to every pixel using block centres `(bx*40+20, by*40+20)`; clamp coordinates at the borders.
4. `bg = max(bgInterp, 60)`.

### G5. Ink and colour masks
```text
dark    = gray < INK_RATIO(0.80) * bg
colored = S >= 0.45 && V >= 0.25 && gray < 0.92 * bg
ink     = dark || colored
colorClass[pixel] = hueClass if (colored) else NONE
```
Then clear: rows `< RULES_STRIP_PX` (keep a copy of the strip crop for OCR), and `EDGE_MARGIN_PX` at left, right and bottom edges. `inkRatio = inkPixels / (1280*720)`. If `< 0.0005` → `E_NO_INK`; if `> 0.35` → `E_TOO_MUCH_INK`.

### G6. Connected components
Two-pass union-find, **8-connectivity**, on the ink mask → `labels: IntArray`. Compute per blob: `area, minX, minY, maxX, maxY (inclusive), sumX, sumY, colorVotes[RED,GREEN,BLUE,YELLOW]`. Drop blobs with `area < MIN_BLOB_AREA_PX` (30) and relabel ids compactly `1..M`. `colorFraction = (sum of votes) / area`; `dominantColor = argmax votes`.

### G7. Colour objects (deterministic fallback labels)
A blob with `colorFraction ≥ 0.35` and a dominant colour becomes a **COLOR object** (any size): `RED→LAVA`, `GREEN→GOAL`, `BLUE→SPRING`, `YELLOW→COIN`. `source = COLOR`, `confidence = 1`. Its rectangle = blob bbox (padded 2 px), converted to normalized coordinates.

### G8. Doodle candidates (what the AI is asked about)
A non-colour blob is a **candidate** iff: `area ≥ 300`, `w ≥ 18 && h ≥ 18`, `w ≤ 320 && h ≤ 324`. Keep the `MAX_CANDIDATES (12)` largest by area; then renumber ids `1..N` in **left-to-right order of centroid x**. Default label of every candidate = `WALL` (`source = DEFAULT`). All other non-colour blobs are always WALL (long lines, big structures).

### G9. Building the level (`LevelBuilder.build`)
1. Final label of each blob: colour object → colour type; candidate → label from AI/user, else `WALL`; non-candidate → `WALL`.
2. Enforce: at most 1 `HERO` and 1 `GOAL` (extras → `WALL`, warning).
3. **Wall mask** = pixels of blobs labelled `WALL`. Non-wall blobs become `LevelObject`s with normalized rectangles. (This is why objects must not touch walls: touching blobs are one blob.)
4. Walls → `WallRectBuilder` (G10). Hero → from `HERO` object (bottom-centre of its bbox) else `SpawnFinder` (G11). Goal → from `GOAL` rect (width/height as drawn).
5. Rules → `PhysicsSpec` (mapping in I3). Theme → AI theme if valid else decided later by light sensor.
6. Hero sprite → `SpriteCutter` (G12).
7. Output `LevelBlueprint` + `List<ValidationIssue>` from `LevelValidator`.

### G10. Walls: 4 px occupancy grid → merged rectangles (`WallRectBuilder`)
1. Grid `320 × 180` (cell 4 px). `cellInk = (count of wall-mask pixels in the 4×4 cell) ≥ WALL_CELL_INK_MIN (4)`.
2. Dilate by `WALL_DILATE_CELLS = 1` (3×3). This closes pinholes in thin pen lines and gives ~0.15 m wall thickness.
3. Merge: for each row extract horizontal runs `[c0, c1)`. Keep a map keyed by `(c0,c1)` of "open" rectangles; if the same run exists in the next row, extend its height; otherwise close it and open a new one. Close all at the end.
4. If the rectangle count exceeds `MAX_WALL_RECTS (5000)`: enlarge the cell to `WALL_CELL_PX * 1.5`, rebuild (at most twice); still too many → `E_TOO_MUCH_INK`.
5. Convert to normalized `NRect`. **Flat floors become one long rectangle** (no seams); slopes become 0.05 m stair-steps that a 0.32 m hero circle rolls over smoothly.
6. **Rendering uses the ink mask bitmap, not these rectangles** (so visuals are smooth).

### G11. Hero spawn (`SpawnFinder`) when no HERO doodle exists
For `x` in `10 %, 15 %, … 50 %` of the width: scan down the wall grid from `RULES_STRIP_PX` to the first wall cell. At the first column that has one: spawn at `(x, yWall - (HERO_RADIUS + 0.2 m))`, check it does not overlap any wall cell; if blocked move up in 0.25 m steps (≤ 2 m). None found → `E_NO_GROUND` / `E_SPAWN_BLOCKED`.

### G12. Sprites (`SpriteCutter`)
Crop the HERO (and, P2, ENEMY) bbox + 4 px from the **colour** warped bitmap; alpha = 255 where the (1 px dilated) blob mask is true else 0; scale to ≤ 128 px; save PNG. **P2 colourise:** inside the crop flood-fill the non-ink pixels from the border to mark "outside"; every remaining enclosed non-ink region is filled with a palette colour (cycle `#FF7043, #29B6F6, #FFCA28, #66BB6A`). No AI is involved in colouring.

### G13. Rules strip OCR (`OcrRuleReader`)
1. Take the strip rows of the warped colour bitmap; compute black-on-white text (ink → 0, else 255) using the same `bg`/`ink` logic; upscale ×2.
2. ML Kit: `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)`; `process(InputImage.fromBitmap(bmp, 0))`; wrap callbacks with `suspendCancellableCoroutine` (no extra dependency). Timeout 3 s. Close the recognizer on app stop.
3. Normalise text and map with `RuleKeywordMapper` (D4). OCR is **best-effort on handwriting**: its result is merged with the AI's `rules` (union, then conflict resolution) and the user can always toggle chips manually.
4. If the strip has no ink, skip OCR entirely (rules = none).

### G14. Set-of-mark overlay for the AI (`SetOfMarkOverlay`)
Draw on a copy of the warped sheet: for each candidate a 3 px coloured box (offset 4 px outside the bbox) and a filled pill with the id number (white text ≥ 28 px). Outline the RULES strip and label it `RULES`. Scale so the long side is `AI_IMAGE_LONG_SIDE (768)`; JPEG quality 85. If there are **no candidates**, skip the AI sketch call (only rules may need reading: skip the call when OCR already found rules).

### G15. Required unit tests for Part G (JVM, synthetic arrays; no Android classes)
* Block-max background: gradient paper 180→240 + a 6 px black line ⇒ mask equals the line (±1 px), **zero** false positives on the gradient.
* Ink/colour: red/green/blue/yellow strokes ⇒ correct `colorClass`; black stroke ⇒ `NONE`.
* Components: two separate boxes ⇒ 2 blobs; diagonal-touching pixels ⇒ 1 blob (8-connectivity); specks `< 30` px dropped; ids compact.
* Candidates: size thresholds, max 12, left-to-right numbering, colour blobs excluded.
* `WallRectBuilder`: horizontal bar ⇒ exactly 1 rectangle; 45° line ⇒ ≈ number of rows; union of rectangles covers every dilated ink cell; no rectangle outside the canvas; respects `MAX_WALL_RECTS`.
* `SpawnFinder`: finds a valid spawn above ground; returns error on empty canvas.
* `RuleKeywordMapper`: every row of D4 + conflict resolution + noise strings.
* `CoordinateMapper`: round trips N↔WS↔screen.
* A synthetic full sketch built in test code (IntArray drawing helpers) ⇒ `analyze` → `build` ⇒ valid blueprint (goal found, hero spawn valid, wall rects > 0) in a generous time bound.

### G16. Debug screen (`PipelineDebugScreen`, debug build)
Shows, with timings per stage: warped image → gray → `bg` → ink mask → blob colouring → candidate boxes → wall rectangles overlay → final JSON size. This screen is the agent's main tool for diagnosing vision bugs on the real phone.

---

## PART H — ON-DEVICE AI LAYER SPEC

### H1. Interfaces and results
```kotlin
enum class AiFailure { MODEL_MISSING, ENGINE_ERROR, TIMEOUT, INVALID_OUTPUT, BUSY, DISABLED, OUT_OF_MEMORY }
sealed interface AiResult<out T> {
    data class Ok<T>(val value: T, val ms: Long) : AiResult<T>
    data class Fail(val reason: AiFailure, val detail: String? = null) : AiResult<Nothing>
}
enum class AiStatus { NOT_STARTED, MODEL_MISSING, LOADING, READY_GPU, READY_CPU, ERROR, UNLOADED }

interface SketchAiCompiler {
    val displayName: String
    suspend fun warmUp(): AiStatus
    suspend fun readSketch(markedImage: File, candidateIds: List<Int>): AiResult<AiSketchReading>
    suspend fun parseVoice(transcript: String): AiResult<RawVoiceCommand>
    suspend fun writeMission(facts: LevelFacts): AiResult<MissionText>
    fun close()
}
```
Two implementations: `LiteRtGemmaCompiler` (real) and `FallbackRuleCompiler` (`readSketch` → `Fail(DISABLED)`; `parseVoice` → keyword parser; `writeMission` → template). Also a `FakeSketchAiCompiler` in test sources for UI/pipeline tests.

### H2. `LiteRtEngineHolder` (application-scoped singleton)
* **Model path resolution** (first that exists and is > 500 MB): `getExternalFilesDir(null)/models/gemma-4-E2B-it.litertlm`, then `filesDir/models/gemma-4-E2B-it.litertlm`. Neither → `AiStatus.MODEL_MISSING` (not an error; no crash).
* **Executor:** `Executors.newSingleThreadExecutor()` → `asCoroutineDispatcher()`; a `Mutex` serialises tasks. *Everything* that touches `Engine`/`Conversation` runs there.
* **Init order:** try **GPU** first
  `EngineConfig(modelPath = path, backend = Backend.GPU(), visionBackend = Backend.GPU(), cacheDir = cacheDir.path)` → `Engine(cfg).also { it.initialize() }`.
  If anything throws (including `LiteRtLmJniException`, `UnsatisfiedLinkError`, `OutOfMemoryError`): do **not** close an engine whose `initialize` threw; retry with `Backend.CPU()` for both backends; if that also fails → `AiStatus.ERROR` with the message in logs/UI. Status → `READY_GPU` / `READY_CPU`.
* **Warm-up:** started by `InkForgeApp` about 1.5 s after the first frame, on the AI executor, never blocking UI. Expose `StateFlow<AiStatus>` for the status chip.
* **Memory pressure:** on `onTrimMemory(TRIM_MEMORY_RUNNING_CRITICAL)` or the Settings toggle *Unload AI*: cancel active work, close conversation(s) then the engine, set `UNLOADED`; lazily reload on the next AI task.
* **Optional (after everything works):** `ExperimentalFlags.enableSpeculativeDecoding = true` (MTP) on GPU, guarded by try/catch and disabled automatically if init fails. NPU backend is **not** attempted in this project.

### H3. One fresh `Conversation` per AI task
Engine stays loaded; each task creates a new short-lived conversation (no history contamination, no growing memory) and closes it:
```kotlin
val cfg = ConversationConfig(
    systemInstruction = Contents.of(systemPrompt),
    samplerConfig = SamplerConfig(topK = 10, topP = 0.9, temperature = 0.2),   // check parameter types in the guide
    thinkingConfig = ThinkingConfig(enableThinking = false),                    // fast, no thought tokens
    maxOutputToken = 400)
engine.createConversation(cfg).use { conv ->
    // stream with a timeout; accumulate chunk text
}
```
* Use `sendMessageAsync(contents)` (Flow) and collect with `withTimeoutOrNull(timeoutMs)`. On timeout call `conversation.cancelProcess()`, wait for the flow to end, then close the conversation → `Fail(TIMEOUT)`.
* Image input: write the marked JPEG to `cacheDir/ai/<uuid>.jpg` and send `Contents.of(Content.ImageFile(path), Content.Text(userPrompt))` (VERIFY constructor; alternative `Content.ImageBytes`). Delete the temp file in a `finally`.
* Read the reply text with the property shown in the official guide (`Message.text` or `toString()` — VERIFY by compiling) and concatenate chunks.
* Record `ms` (monotonic clock around the whole task) for telemetry.

### H4. Exact prompts (put in `Prompts.kt` as constants)

**SKETCH_SYSTEM**
```text
You are the sketch reader of a 2D physics game. You receive ONE photo of a paper drawing.
Software has drawn numbered coloured boxes around separate doodles. Your only jobs:
1) label each numbered box, 2) read handwritten rule words in the top strip marked RULES, 3) pick a hero power and a theme.
Reply with ONE JSON object and nothing else: no markdown, no explanation, no code fences.

Object types (use exactly these words):
WALL = platforms, lines, scribbles, anything not listed below
SPRING = coiled spring or zigzag coil
SPIKE = row of sharp triangles or teeth
LAVA = flames, fire, wavy lava
COIN = small circle, star or gem to collect
GOAL = flag, big star, door, trophy
HERO = the playable character (person or animal), at most one
ENEMY = a monster or creature to avoid
ICE_PAD = snowflake or ice crystals
FAN_UP = fan or arrows pointing up

Rule words (use exactly these words, only if clearly written inside the RULES strip):
MOON_GRAVITY, HEAVY_GRAVITY, ICE_FLOOR, STICKY_FLOOR, BOUNCY, DOUBLE_SPEED, TINY_HERO, GIANT_HERO
("moon" or "space" -> MOON_GRAVITY, "ice" or "slip" -> ICE_FLOOR, "2x" or "fast" -> DOUBLE_SPEED)

hero_power (only if a HERO exists): DOUBLE_JUMP (wings, springy shoes), DASH (rocket, speed lines),
LOW_GRAVITY_GLIDE (cape, parachute, umbrella), otherwise NONE.
theme: PAPER_DAY or NEON_NIGHT (NEON_NIGHT only if the drawing is clearly night, space or neon).
If unsure about a box, label it WALL with confidence below 0.5.

Output format:
{"objects":[{"id":1,"type":"WALL","confidence":0.0}],"rules":[],"hero_power":"NONE","theme":"PAPER_DAY"}
```
**SKETCH_USER** = image + `"Label the boxes with these ids: {ids}. Return the JSON now."`

**VOICE_SYSTEM**
```text
You control a 2D physics game by voice. Convert the player's sentence into tool calls.
Reply with ONE JSON object only: {"calls":[...]}. No markdown. At most 3 calls.
If the sentence matches no tool, reply {"calls":[]}.
Tools:
{"tool":"set_gravity","preset":"MOON|EARTH|HEAVY|FLIP"}
{"tool":"set_surface","surface":"NORMAL|ICE|STICKY"}
{"tool":"spawn_enemies","count":1,"speed":"SLOW|NORMAL|FAST"}   (count 1 to 3)
{"tool":"scale_hero","size":"TINY|NORMAL|GIANT"}
{"tool":"set_theme","theme":"PAPER_DAY|NEON_NIGHT"}
{"tool":"set_speed","multiplier":"NORMAL|DOUBLE"}
Examples:
"low gravity please" -> {"calls":[{"tool":"set_gravity","preset":"MOON"}]}
"make the floor slippery and flip gravity" -> {"calls":[{"tool":"set_surface","surface":"ICE"},{"tool":"set_gravity","preset":"FLIP"}]}
"two fast monsters" -> {"calls":[{"tool":"spawn_enemies","count":2,"speed":"FAST"}]}
"make me tiny" -> {"calls":[{"tool":"scale_hero","size":"TINY"}]}
"hello there" -> {"calls":[]}
```
**VOICE_USER** = the transcript only.

**MISSION_SYSTEM**
```text
You name platform-game levels. Reply with ONE JSON object only: {"title":"...","intro":"..."}.
title: at most 5 words. intro: at most 18 words, energetic, no emojis, no quotation marks.
```
**MISSION_USER** = `Level facts: theme=…, rules=[…], coins=N, enemies=N, hazards=N, hero_power=…`.

### H5. `AiJsonParser`
1. Strip Markdown fences. 2. Find the first `{` and scan with a brace counter that respects strings and escapes to the matching `}`; if none → `INVALID_OUTPUT`. 3. Remove trailing commas with `,\s*([}\]])` → `$1`. 4. Decode with the lenient `Json`. 5. Run the validation in F2 / F3 / F4. 6. For the sketch call only: on `INVALID_OUTPUT` retry **once** with `"\nReturn ONLY valid JSON."` appended; the total stays within the timeout.

### H6. Orchestration, timeouts, fallbacks

| Task | Timeout | If it fails |
|---|---|---|
| `readSketch` | 20 s | Use CV labels (colour) + OCR rules; chip "AI: rules only"; user can still edit labels by tapping |
| `parseVoice` | 6 s | `VoiceKeywordParser` |
| `writeMission` | 6 s | `MissionComposer` template |
| warm-up | n/a | status chip shows reason |
Also: deterministic **pre-pass** for voice: reset phrases ("normal", "reset", "back to normal", "undo") are handled locally (no AI) as `ResetToBlueprint`.
`readSketch` is skipped if there are no candidates (and rules were already found by OCR).

### H7. Cache and telemetry
In-memory LRU(5) keyed by SHA-256 of the marked JPEG bytes → `AiSketchReading` (not persisted). Record for the Power Panel: `aiStatus`, `aiBackend` (`GPU`/`CPU`/`none`), `aiLastMs`, `aiLastTask`.

### H8. Required tests (JVM)
`AiJsonParserTest` with **≥ 20 cases**: valid; fenced; text before/after JSON; trailing comma; unknown enum values; wrong case ("spring"); duplicate ids; ids not in candidates; low confidence → WALL; two HEROes; two GOALs; missing fields; nested braces inside strings; empty string; JSON array instead of object; truncated JSON; extra keys. Plus: timeout/fallback behaviour using `FakeSketchAiCompiler` + `kotlinx-coroutines-test`; `VoiceKeywordParserTest`; tool-call validator (clamps, max 3, unknown tool).

---

## PART I — PHYSICS AND GAMEPLAY SPEC

**JBox2D is used only for walls (static) and the hero (dynamic).** Everything else (coins, hazards, springs, goal, zones, enemies) is simple code using circle-vs-rectangle overlap tests and raycasts. This keeps the physics API surface tiny and testable. The JBox2D member names below are the *believed* shapes — verify by compiling (Part B5).

### I1. World build (`JBox2dWorldBuilder`)
* `World(Vec2(0f, -g * sign))` with `g` = `physics.gravityY` clamped `[2.5, 25]`, `sign = +1` (−1 when flipped).
* One **static body** at the origin holding **one polygon fixture per wall rectangle** (`PolygonShape.setAsBox(hw, hh, centerVec, 0f)`), `friction = 0.2`, `restitution = physics.restitution`. Plus invisible left/right boundary boxes just outside x = 0 and x = 16 (height ±20 m).
* **Hero body:** dynamic, `fixedRotation = true`, `bullet = true`, one `CircleShape` radius `HERO_RADIUS_M * heroScale`, `density 1`, `friction 0.1`, `restitution 0`, position = spawn.
* Step: `world.step(PHYSICS_DT, VEL_ITERS, POS_ITERS)` with an accumulator; at most `MAX_STEPS_PER_FRAME` per rendered frame; clamp frame delta to 0.05 s.
* Death by falling: normal gravity → `y < -PIT_MARGIN_M`; flipped → `y > WORLD_H + PIT_MARGIN_M`. Safety net: `|y| > WORLD_H + 20` → treat as death.

### I2. Hero controller (`HeroController`, runs before each `world.step`)
```text
g = gravityMagnitude; sign = gravitySign
grounded  = any of 3 raycasts hits a wall: origins (x-0.6r, x, x+0.6r) at hero y, direction (0,-sign), length r+0.10
coyote    = grounded ? COYOTE_S : max(0, coyote - dt)
jumpBuf   = jumpPressedEvent ? JUMP_BUFFER_S : max(0, jumpBuf - dt)      // jumpPressedEvent is a one-shot flag
if grounded: airJumpsLeft = (power == DOUBLE_JUMP) ? 1 : 0
surface   = ICE_PAD overlap ? ICE : physics.surface
maxSpeed  = RUN_SPEED * speedMult * (surface == STICKY ? STICKY_SPEED_MULT : 1)
target    = tilt * maxSpeed
accel     = grounded ? (ICE: ICE_ACCEL, STICKY: STICKY_ACCEL, else GROUND_ACCEL) : AIR_ACCEL
brake     = (ICE: ICE_BRAKE, else IDLE_BRAKE)
v = hero.linearVelocity
if dashTimer > 0:  v.x = dashDir * DASH_SPEED; dashTimer -= dt
else if grounded and |tilt| < deadzone:  v.x = moveToward(v.x, 0, brake*dt)
else: v.x = moveToward(v.x, target, accel*dt)
jumpHeight = clamp(1.8 * sqrt(14/g), 1.8, 4.5);  jumpSpeed = sqrt(2*g*jumpHeight)
if jumpBuf > 0 and coyote > 0:  v.y = sign*jumpSpeed; jumpBuf = 0; coyote = 0
else if jumpPressedEvent and not grounded: usePower()      // DOUBLE_JUMP: if airJumpsLeft>0 {v.y = sign*0.9*jumpSpeed; airJumpsLeft--}
                                                            // DASH: if cooldown ready {dashTimer=DASH_TIME_S; dashDir=facing; cooldown=DASH_COOLDOWN_S}
hero.gravityScale = (power == LOW_GRAVITY_GLIDE && jumpHeld && !grounded && v.y*sign < 0) ? GLIDE_GRAVITY_SCALE : 1
hero.linearVelocity = v
```
`facing` = sign of the last non-zero tilt (default +1). Hero sprite is mirrored by `facing` and flipped vertically when gravity is flipped. Required unit tests: jump apex height within ±15 % of the formula for g = 14, 3.5, 24; coyote and buffered jump; double jump once only; ice slides longer than normal; flipped gravity jumps "down".

### I3. Rules → physics (`LevelBuilder`)
`MOON_GRAVITY` → `gravityY = 3.5`; `HEAVY_GRAVITY` → `24`; `ICE_FLOOR` → `surface = ICE`; `STICKY_FLOOR` → `STICKY`; `BOUNCY` → `restitution = 0.85`; `DOUBLE_SPEED` → `speedMultiplier = 1.6`; `TINY_HERO` → `heroScale = 0.6`; `GIANT_HERO` → `1.6`. Always clamp: gravity `[2.5, 25]`, restitution `[0, 0.95]`. Defaults: `14 / 0 / NORMAL / 1 / 1`.

### I4. Triggers (`TriggerSystem`, after `world.step`)
Overlap test: hero circle vs object rectangle in world metres (`circleIntersectsRect`, pure function, unit-tested). Hazard rectangles are shrunk by `HAZARD_SHRINK` (12 %) on every side.

| Object | Rule |
|---|---|
| COIN | first overlap collects it (remove, `coins++`, haptic tick, particle burst) |
| LAVA / SPIKE | overlap while not invulnerable → death |
| SPRING | overlap **and** hero falling (`v.y*sign < 0.5`) **and** hero centre above the rect centre → `v.y = sign * sqrt(2*g*springHeight)` with `springHeight = clamp(4.0*sqrt(14/g), 4.0, 8.0)`; 0.15 s re-trigger cooldown; haptic bounce |
| GOAL | overlap with goal rect expanded 20 % → `WON` |
| FAN_UP | overlap → `v.y += sign * FAN_ACCEL * dt` (add `FAN_ACCEL = 22f` to `Config.kt`) |
| ICE_PAD | hero overlapping the pad rect (expanded 0.3 m upward) → surface ICE |
| CHECKPOINT | (created by the Director) hero within 0.6 m → becomes the respawn point |

### I5. Enemies (`EnemySystem`, code-driven, not Box2D bodies)
Actor: position, half-size `ENEMY_SIZE_M/2`, direction ±1, speed (`SLOW/NORMAL/FAST` from Config), `alive`. Each step: ray down from `(x, y+0.6)` length 2.0 → ground y (none → reverse direction); set `y` toward `groundY + halfH` (lerp 0.5); forward wall ray `(x,y)→(x+dir*0.5,y)` hits wall → reverse; ledge ray at `x+dir*0.4` straight down 1.0 → no hit → reverse; `x += dir*speed*dt`. Hero contact: if hero falling (`v.y*sign < -1`) **and** hero centre above enemy centre by `≥ 0.15` → stomp (enemy dies, hero `v.y = sign*0.8*jumpSpeed`, haptic click); otherwise hero dies. ENEMY doodles spawn at the bbox bottom-centre snapped to the ground by a downward ray. Voice-spawned enemies appear at `hero.x ± 5 m` snapped to ground (skip if no ground).

### I6. Game state machine
`PLAYING → DYING (RESPAWN_DELAY_S) → PLAYING (invulnerable INVULN_S)`; `PLAYING → WON`; `PAUSED` freezes the loop. Counters: deaths, coins, elapsed time (excluding pauses). Respawn at the last activated checkpoint else spawn; velocity zeroed; gravity/rules persist.

### I7. Voice Director
Flow: **hold mic** → `VoiceInput` (on-device recogniser if `isOnDeviceRecognitionAvailable`, else standard recogniser labelled "online recogniser", else typed box) shows partial text → **release** → final transcript → (1) local reset pre-pass → (2) if AI ready: `parseVoice` (6 s) else (3) `VoiceKeywordParser` → validator (F3) → `GameCommand`s into the queue → HUD shows for 3 s: `Heard: "…"`, `Applied: set_gravity(MOON) • 1.4 s`. Commands (all executed on the game thread):
* `SetGravity(preset)` — MOON=3.5, EARTH=14, HEAVY=24, FLIP toggles sign; `world.gravity = Vec2(0, -g*sign)`; wake the hero; jump speed recomputed from the new `g`.
* `SetSurface`, `SetSpeed`, `SetTheme` — set the state variables.
* `ScaleHero(size)` — destroy the hero fixture and create a new circle with the new radius; move the hero 0.05 m away from the floor to avoid penetration.
* `SpawnEnemies(count, speed)` — see I5.
* `ResetToBlueprint` — restore the physics spec from the level (gravity, surface, speed, scale, theme), keep position and progress.
`VoiceKeywordParser` table: `moon|low gravity|space → MOON`; `heavy|high gravity → HEAVY`; `flip|invert|upside → FLIP`; `ice|slip → ICE`; `sticky|mud → STICKY`; `enem|monster|chaser|zombie` + number words (one/two/three/1/2/3) + `fast|quick → FAST`, `slow → SLOW`; `tiny|small|shrink → TINY`; `giant|big|grow → GIANT`; `night|neon|dark → NEON_NIGHT`; `day|paper|light → PAPER_DAY`; `double|2x|fast mode → DOUBLE`.

### I8. Adaptive Director (rule-based — label it exactly that)
* Keep a ring buffer of the hero's **grounded positions**, one sample per 0.5 s while grounded (last 16).
* On each death record its position. If **≥ 2 deaths within 1.5 m** of each other and no checkpoint exists within 3 m before that spot: add a `CHECKPOINT` at the **oldest grounded sample that is ≥ 2 m away from the death cluster** (never behind the spawn). Show caption `Director (rule-based): checkpoint added before the spot you keep falling.`
* After **5 total deaths** on a level: enemy speeds ×0.8 once and caption `Director (rule-based): assist on.`
* No ML, no persistence. Unit-test with scripted death sequences.

### I9. Rescan-to-fix
From Play/Result: *Re-scan ink* → Capture (flag `rescan = true`) → same pipeline → carry over: rules (if the new strip has none, keep the previous set; checkbox "Keep previous rules" default on), theme override, coins and deaths counters, and the **hero spawn = last grounded position if it is free of walls**, else the new default spawn. Checkpoints are cleared. The Review screen is shown again (fast path: the user can tap PLAY immediately).

---

## PART J — SENSORS, HAPTICS, AUDIO, TELEMETRY, THEMES AND RENDERING

### J1. Sensors
* **`TiltSensorManager`:** register in `onResume`, unregister in `onPause`, `SENSOR_DELAY_GAME`. Use `TYPE_GRAVITY` else `TYPE_ACCELEROMETER` (low-pass). Mapping and calibration exactly as in E4. Expose `@Volatile var tilt: Float` and a `zero()` function (captures the baseline). If neither sensor exists → touch buttons are forced on.
* **`AmbientLightManager`:** `Sensor.TYPE_LIGHT`, value in lux. **Hysteresis:** switch to NEON_NIGHT when lux `< LUX_NIGHT (60)` continuously for `LUX_HOLD_MS (1000)`; back to PAPER_DAY when `> LUX_DAY (120)` for 1000 ms. Settings: `Theme mode = AUTO | DAY | NIGHT`.
* **Theme priority:** (1) explicit user/voice override → (2) light sensor in AUTO (live switching allowed, with hysteresis) → (3) AI theme suggestion (only if the light sensor is unavailable) → (4) PAPER_DAY.
* The Capture screen also uses lux to warn "Too dark — add light" below 40 lux.

### J2. Haptics (`HapticsManager`)
Get the vibrator via `VibratorManager.defaultVibrator` (API 31+) else the legacy `Vibrator`. Skip silently if `!hasVibrator()` or the Settings toggle is off. Rate limit `HAPTIC_MIN_INTERVAL_MS (60)`. If API ≥ 30 and `areAllPrimitivesSupported(...)` is true use `VibrationEffect.startComposition()`, otherwise `createOneShot`/`createWaveform` (API 26).

| Event | Composition (API 30+) | Fallback |
|---|---|---|
| COIN | `PRIMITIVE_TICK` @0.6 | one-shot 15 ms, amplitude 80 |
| SPRING | `PRIMITIVE_CLICK` @1.0 then `PRIMITIVE_QUICK_RISE` @0.6 | waveform `[0,25,40,25]` amps `[0,200,0,255]` |
| DEATH (lava/spike/enemy) | `PRIMITIVE_THUD` @1.0 twice | one-shot 120 ms, amplitude 255 |
| HARD LANDING (impact speed > 6 m/s) | `PRIMITIVE_LOW_TICK` @0.5 | one-shot 20 ms, amplitude 120 |
| STOMP | `PRIMITIVE_CLICK` @0.8 | one-shot 30 ms, amplitude 180 |
| GOAL | `PRIMITIVE_QUICK_RISE`, `PRIMITIVE_SLOW_RISE`, `PRIMITIVE_CLICK` | waveform rising `[0,30,40,60,40,90]` amps `[0,80,0,160,0,255]` |

### J3. Audio and speech
* **TTS (`GameMasterVoice`):** `TextToSpeech` initialises asynchronously; set locale `en-IN`, fall back to `Locale.US`; if unavailable use captions only. Speak `missionTitle` + `missionIntro` at level start and a random quip on win/loss (6 templated quips each). **Captions are always shown** (3 s) regardless of audio. `QUEUE_FLUSH` so lines never pile up.
* **Sound effects (P2, `SoundManager`):** generate short 16-bit mono 22 050 Hz PCM buffers procedurally (coin = two-tone ping, spring = rising sweep, death = low thump, goal = 3-note arpeggio), write as WAV to `cacheDir`, load into `SoundPool(maxStreams = 6)` with game audio attributes; vary playback rate with impact speed. No audio files in assets.

### J4. Telemetry (`TelemetryMonitor` + `PhonePowerPanel`) — every value measured
| Field | Source |
|---|---|
| FPS (rolling average of `FPS_WINDOW_FRAMES`) and worst frame ms | render-loop timestamps (`System.nanoTime`) |
| Refresh rate now / max supported | `Display.refreshRate`, `Display.supportedModes` |
| AI status, backend (GPU/CPU/none), last task + ms | `LiteRtEngineHolder` |
| Battery % | `BatteryManager.BATTERY_PROPERTY_CAPACITY` |
| Battery temperature °C | sticky `ACTION_BATTERY_CHANGED` → `EXTRA_TEMPERATURE` ÷ 10 |
| Thermal status | `PowerManager.currentThermalStatus` (API 29+) mapped to NONE/LIGHT/MODERATE/SEVERE/CRITICAL/EMERGENCY/SHUTDOWN; "n/a" below API 29 |
| Memory | `Runtime` used heap, `Debug.getNativeHeapAllocatedSize()` |
| Active sensors | badges for TILT, LIGHT, HAPTICS, MIC, CAMERA only while really in use |
Sampling: a coroutine every `TELEMETRY_PERIOD_MS (1000)`; FPS written by the render thread via atomics; UI collects a `StateFlow`. The panel is a collapsible glass pill with a **Copy snapshot** button (copies the numbers as text to the clipboard for `docs/TEST_LOG.md`). Never display a placeholder number: if a value is unavailable show `n/a`.

**Refresh rate request:** on API ≥ 30 call `surface.setFrameRate(maxSupportedHz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)` when the surface is created; also set `window.attributes.preferredRefreshRate = maxSupportedHz`. The measured FPS decides what is reported — never hard-code 165.

### J5. Rendering (`GameSurfaceView` + `Renderer`)
* Dedicated render thread; loop: drain command queue → read input → fixed-step physics/controller/triggers/enemies → draw. Draw with `holder.lockHardwareCanvas()`; if that throws or returns null use `lockCanvas()`. Stop/join the thread on `surfaceDestroyed` and on activity pause; restart on resume.
* **Letterbox:** world 16:9 scaled to fit screen height and centred; side bars filled with the theme background (HUD buttons live in the side bars on wide phones). The activity is immersive-fullscreen with `FLAG_KEEP_SCREEN_ON`, cutout mode `SHORT_EDGES`, and handles insets.
* **Draw order:** background → (P2) 2 parallax layers → **wall ink bitmap** → objects → enemies → hero → particles → (HUD in Compose above the surface).
* **Wall ink layer:** an `ALPHA_8` bitmap built once at level load from the wall mask (1280×720), drawn with a `Paint` whose colour is the theme's ink colour and `isFilterBitmap = true` (smooth edges). **NEON_NIGHT glow:** at level load build a blurred copy (downscale to 640×360, 3 box-blur passes radius 6, upscale) and draw it first with the neon colour at ~40 % alpha — no per-frame blur, no `BlurMaskFilter`.
* **Objects:** SPRING = coil polyline that squishes for 0.15 s after a bounce; SPIKE = triangle row filling the bbox; LAVA = bbox with a sine-wave top edge animated by time; COIN = ellipse whose width oscillates (rotation illusion); GOAL = flag/star in the theme colour with a gentle pulse; ICE_PAD/FAN_UP = tinted rectangles with simple icons; checkpoints = small flags.
* **Hero:** `hero.png` sprite scaled to `2.4 × radius` if present, else a default vector character (circle head, body, eyes). Enemies likewise (`ENEMY` crop or a default blob with eyes).
* **Particles:** pooled array (max 200) for coin/death/landing bursts.
* **Palettes**
  * PAPER_DAY: bg `#F6F1E4`, ink `#1F1B16`, lava `#E64A19`, spike `#6D4C41`, coin `#FFC107`, goal `#2E7D32`, spring `#1E88E5`, enemy `#8E24AA`.
  * NEON_NIGHT: bg gradient `#0B1020 → #1B1038`, ink `#7CF7FF`, lava `#FF3D71`, coin `#FFE066`, goal `#5CFF9D`, spring `#4DA3FF`, enemy `#D26BFF`.
* **Parallax (P2):** layer offsets = `tilt * 10 px` and `tilt * 20 px`.

---

## PART K — IMPLEMENTATION PHASES (EXECUTE IN ORDER; DO NOT SKIP EXIT CHECKS)

Time budget for a ~7-hour build: P0 0.5 h · P1 1.25 h · P2 1.75 h · P3 1.5 h · P4 1.0 h · P5 1.0 h. **Hard feature freeze at hour 6.** Remaining time = testing, video, deck. Every phase ends with: build + tests green, commit, `docs/PROGRESS.md` updated, Phase Report (Part C rule 15).

### PHASE 0 — Toolchain, dependencies and verification spikes (≈ 30 min)
**Tasks**
1. Apply Part B (dependencies, manifest). Sync. If a Kotlin-metadata error appears, upgrade Kotlin + serialization plugin to the same newer version. Run `.\gradlew.bat assembleDebug`.
2. Create `docs/VERIFIED_APIS.md`, `docs/PROGRESS.md`, `docs/TEST_LOG.md` (template from Part L), `LICENSES.md` skeleton (JBox2D, CameraX, ML Kit, LiteRT-LM, Gemma terms, Kotlin/Compose, JUnit; plus Google AI Edge Gallery if any code is reused).
3. Create `Config.kt`, `Log.kt`, `Enums.kt` and a **Debug screen** (visible in debug builds) with five spike buttons:
   * **Spike A (JVM test):** JBox2D — a dynamic circle falls onto a static box and comes to rest at the expected height; also a polygon fixture built with `setAsBox(hx, hy, center, 0f)`; raycast hits the box.
   * **Spike B:** ML Kit OCR on a generated bitmap containing block capitals `MOON` → text contains `MOON` (show result on screen).
   * **Spike C:** LiteRT-LM smoke test — if the model exists: GPU→CPU init, text prompt "Reply with the single word OK", then an image test with a generated bitmap containing a red circle: "What colour is the circle? One word." Show reply, backend, ms. If the model is missing show `MODEL_MISSING` cleanly.
   * **Spike D:** CameraX `PreviewView` + `ImageCapture` in a `UseCaseGroup` with the preview `viewPort`, capture → `Bitmap`, show size and memory; confirm capture is capped (not 50 MP).
   * **Spike E:** a `SurfaceView` render loop drawing the measured FPS and logging `display.refreshRate` + `supportedModes`; test `setFrameRate`.
4. Fill `docs/VERIFIED_APIS.md` with everything verified (B5 list).
**Exit check:** `.\gradlew.bat testDebugUnitTest assembleDebug` passes; Spike A test green; Spikes B–E run on the phone (human confirms) or fail gracefully with a clear message; `VERIFIED_APIS.md` filled.
**Human check:** install on phone, press each spike button, send the agent the on-screen results.

### PHASE 1 — Domain, physics engine and a playable hard-coded level (≈ 1 h 15 m)
**Files:** `domain/*`, `game/CoordinateMapper, JBox2dWorldBuilder, HeroController, TriggerSystem, EnemySystem, GameEngine, GameCommand, GameSurfaceView, Renderer, SampleLevels`, `sensors/TiltSensorManager`, `core/HapticsManager` (basic patterns), `TelemetryMonitor` (FPS + refresh only), `ui/HomeScreen, GamePlayScreen`, `MainActivity` navigation.
**Behaviour:** *Play Demo Level* runs two hard-coded blueprints built by a small helper (`rect(x,y,w,h)` in metres; ramps made from many small rectangles): Level 1 = flat ground, ramp, pit with lava, spring, coins, goal. Level 2 = adds an enemy, spikes, ice pad. Tilt + tap controls, on-screen fallback buttons, particles, pause, win/lose, immersive mode, rotation-safe lifecycle.
**Tests (JVM):** `CoordinateMapperTest`; `JBox2dWorldBuilderTest` (hero falls and rests on ground; wall count; restitution applied); `HeroControllerTest` (jump apex ±15 % at g = 14 / 3.5 / 24; coyote; buffer; double jump once; ice vs normal stopping distance; flipped gravity); `TriggerSystemTest` (`circleIntersectsRect`, coin once, lava death, spring bounce, goal win, shrink); `EnemySystemTest` (patrol reverses at ledge/wall, stomp vs side hit); `TiltMapperTest` (ROTATION_90 / 270 signs, dead zone, clamp).
**Exit check:** all tests green; `assembleDebug` passes. **Human check:** level plays smoothly; clockwise rotation moves the hero right in **both** landscape orientations (fix and record if not); FPS shown; no crash on rotation/pause/resume.

### PHASE 2 — Vision pipeline, camera capture, OCR, review (manual) and validator (≈ 1 h 45 m)
**Files:** everything in `vision/` (Part E1), `ui/ProcessingScreen, CompileVerifyScreen (manual chips), PipelineDebugScreen`, `domain/ValidationIssue`.
**Behaviour:** *Scan Paper* → Capture screen (guide, RULES strip, tips, light warning, gallery picker, demo sketch) → Processing → Review with **colour-code labels + OCR rules** (no AI yet) → Play. Review: tap box to cycle type; rule chips toggle; theme/hero-power selectors; "tap sheet to place goal" when missing; validator banner; PLAY disabled on errors.
**Tests:** all of G15; `LevelValidatorTest`; `LevelBuilderTest` (labels → objects/walls/rules → physics spec); an end-to-end JVM test: synthetic sheet (IntArray) → analyze core → build → blueprint valid → hero can walk right on the generated floor in a JBox2D world (scripted input).
**Exit check:** tests green; analyze + build timings logged (target ≤ ~1.5 s total on the phone; record actual). **Human check:** (a) the demo sketch works end-to-end; (b) 3 real photos from Step 7 (including a coloured one and the empty one) give sensible walls, or sensible errors; (c) Debug screen stages look right; report constants that need tuning (edit `Config.kt` only).

### PHASE 3 — On-device Gemma labelling, mission text, TTS (≈ 1 h 30 m)
**Files:** everything in `ai/` (Part E1), `SetOfMarkOverlay`, status chip, `SettingsScreen` (model path + status, *Unload AI*, theme mode, tilt sensitivity/invert/zero, touch controls, haptics/sound toggles, show Power Panel), `InkForgeApp` warm-up.
**Behaviour:** Review shows AI-assigned labels on the numbered boxes (source badge AI/COLOR/USER), AI rules and hero power merged with OCR rules, mission title/intro (AI or template) read by TTS with captions. All fallbacks from H6 work with the model **absent**, **slow**, or **garbage output**.
**Tests:** H8 in full; `SetOfMarkOverlay` pure-geometry test (ids/boxes inside the canvas); orchestration tests with `FakeSketchAiCompiler` for success / timeout / invalid / busy.
**Exit check:** tests green. **Human check:** with the model pushed: a drawing with spring/spikes/coin/hero/goal gets sensible labels (record the correct/total ratio in `TEST_LOG.md`); airplane mode works; deleting the model gives a clean "rules only" path; first-load and per-call times recorded; kill/restart app → engine reloads once.

### PHASE 4 — Voice Director, Rescan-to-fix, Adaptive Director (≈ 1 h)
**Files:** `ai/VoiceInput, VoiceKeywordParser`, `game/AdaptiveDirector`, GameCommand handling, HUD mic + typed-command box, rescan flow, `docs` updates.
**Tests:** `VoiceKeywordParserTest` (every phrase in I7), tool-call validator (clamps, max 3, unknown), command application test (`SetGravity` changes world gravity and jump speed; `ScaleHero` changes radius; `ResetToBlueprint`), `AdaptiveDirectorTest` (scripted deaths → checkpoint position rule; assist after 5), rescan carry-over test (pure function).
**Exit check:** tests green. **Human check:** speak 6 commands (online/offline recogniser noted honestly in the log); airplane mode; typed fallback; mic permission denied path; rescan after adding a bridge keeps the hero in place.

### PHASE 5 — Hardware polish, Power Panel, persistence, freeze (≈ 1 h)
**Tasks:** ambient-light theme switching with hysteresis; haptic patterns (J2); full `PhonePowerPanel` (J4) with Copy snapshot; neon glow; (P2, in this order) sound effects → sprite colourisation → parallax → My Levels persistence; corner-adjust handles (P1) if not done; `LICENSES.md` complete; repo `README.md` for judges (what it is, how to build/run, model push, honest feature list, architecture diagram in text, test results link).
**HARD FEATURE FREEZE** after this phase's P1 items.
**Final verification:** `.\gradlew.bat testDebugUnitTest assembleDebug`; run the Part L manual matrix on the phone with **5 real drawings** (one deliberately broken, one empty); fill `docs/TEST_LOG.md` with measured numbers and honest pass/fail; produce `app-debug.apk` and an `adb install -r` command line in the README.
**Exit check:** Definition of Done (Part L) satisfied or deviations documented.

---

## PART L — TEST PLAN AND DEFINITION OF DONE

### L1. Automated (JVM, `testDebugUnitTest`) — minimum coverage
Coordinate math · tilt mapping · hero controller · triggers · enemies · world builder · every vision algorithm (G15) · level builder/validator · AI JSON parser (≥ 20 cases) · voice keyword parser · tool-call validator · command application · adaptive director · rescan carry-over · orchestration with fake AI (success/timeout/invalid/busy). All pure logic must be testable **without** Android classes (use `IntArray`/`ByteArray` cores).

### L2. Manual matrix on the real phone (record results in `docs/TEST_LOG.md`)
| # | Scenario | Pass criteria |
|---|---|---|
| 1 | Cold start → Home | no crash; AI chip shows a truthful state |
| 2 | Rotate phone between both landscapes during Home/Capture/Play | no crash; tilt direction correct in both |
| 3 | Camera permission denied → gallery path | friendly message; gallery works |
| 4 | Capture in low light | warning shown; result may be an error message, never a crash |
| 5 | Five real drawings (incl. 1 coloured, 1 deliberately broken, 1 empty) | sensible level or sensible error; no crash |
| 6 | Model absent | "rules only" path works end-to-end |
| 7 | Model present, **Airplane mode ON** | labelling, mission text and play all work |
| 8 | Voice: mic granted / denied; offline recogniser / typed box | each path works and is labelled honestly |
| 9 | Rescan-to-fix after adding a bridge | hero stays; new bridge is solid |
| 10 | 10 consecutive scans | no out-of-memory crash |
| 11 | 10-minute play soak | stable FPS; record battery %, temperature, thermal status before/after |
| 12 | Pause/resume, home button, screen off/on during play | no crash; no duplicated render threads |

### L3. Performance — measure, never assume (record actual numbers)
Cold start to Home · `analyze` ms · `build` ms · AI sketch ms (first vs warm) · AI voice ms · first-load model ms · average FPS and worst frame ms during play · measured refresh rate · battery temperature and thermal status after 10 minutes. **Do not put any target number in the pitch unless it appears in `TEST_LOG.md`.**

### L4. `docs/TEST_LOG.md` template
```markdown
# InkForge AI — Test Log
Device: <model>, Android <ver>, build <debug apk sha/commit>, date <…>
## Automated
| Suite | Tests | Passed | Failed |
## Manual matrix (Part L2)
| # | Result | Notes |
## Real drawings (5)
| # | Drawing | Labels correct/total | Rules found | Playable? | Notes |
## Measurements
| Metric | Value | How measured |
## Known issues
```

### L5. Definition of Done
- [ ] `.\gradlew.bat testDebugUnitTest assembleDebug` green; APK installs with `adb install -r`.
- [ ] Phases 0–5 exit checks passed or deviations documented in `PROGRESS.md`.
- [ ] No `INTERNET` permission in the merged manifest.
- [ ] Every AI feature verified with the model present **and** absent.
- [ ] No fake numbers anywhere; all labels honest (Part C rules 8 and 10).
- [ ] `LICENSES.md`, `README.md`, `docs/TEST_LOG.md`, `docs/VERIFIED_APIS.md`, `docs/PROGRESS.md` complete.
- [ ] No models, keys, `local.properties`, or private photos in git history.

---

## PART M — ERROR HANDLING MATRIX (BEHAVIOUR IS MANDATORY)

| Condition | Behaviour | User sees |
|---|---|---|
| Camera permission denied | offer gallery + demo sketch | "Camera is off — pick a photo instead" |
| Camera bind failure | log, offer gallery | same |
| Capture/gallery image fails to decode | abort analysis | "Couldn't read that image" |
| `OutOfMemoryError` in analyze/AI | free bitmaps, retry once at smaller size, else abort | "Not enough memory — try again" |
| Blank page / `E_NO_INK` | stay on Capture | "No drawing found — use a dark pen and better light" |
| `E_TOO_MUCH_INK` | return to Capture | "Too much ink — fill the frame with plain paper" |
| No ground / spawn blocked | Review with PLAY disabled | explanation + "Rescan" |
| No goal | Review allows tap-to-place goal | "Tap the sheet to place the goal" |
| OCR fails/timeouts | continue with no rules | chips manually toggleable |
| Model file missing | status `MODEL_MISSING`; fallback labels/voice/mission | chip "AI: unavailable — using rules" |
| GPU init fails | auto-retry CPU | chip shows `CPU` |
| CPU init fails | status `ERROR`, fallback | chip with short reason |
| AI timeout | cancel generation, close conversation, fallback | chip "AI timed out — rules only" |
| AI invalid JSON (after one retry) | fallback | same |
| AI says nonsense ids/types | validator drops/demotes silently | nothing |
| Low memory broadcast | unload engine | chip "AI unloaded" |
| Mic permission denied | typed-command box only | hint text |
| Speech recogniser unavailable | typed-command box | hint text |
| TTS unavailable | captions only | captions |
| No vibrator / haptics off | skip silently | nothing |
| No light sensor | theme from AI/PAPER_DAY | nothing |
| No gravity/accelerometer | touch buttons forced on | nothing |
| `lockHardwareCanvas` fails | use `lockCanvas` | nothing |
| Surface destroyed / app paused | stop and join render thread; resume safely | nothing |
| Unhandled exception in render thread | log, stop loop, show error screen with *Back* | "Something went wrong" |

---

## PART N — PROMPTS FOR GOOGLE ANTIGRAVITY

The **single Master Prompt** is delivered as a separate file `MASTER_PROMPT.md` (copy it into the first message of a fresh agent session). The agent works through all phases itself and pauses at human gates.

**Replies you can send at a gate:**
* `CONTINUE` — proceed to the next phase.
* `FIX: <paste logcat / screenshot description / numbers>` — repair the current phase; do not advance.
* `STATUS` — print the Phase Report and `docs/PROGRESS.md` summary.
* `RESUME` (new session) — "Read INKFORGE_MASTER_BLUEPRINT.md and docs/PROGRESS.md, tell me exactly where we stopped, then continue from there."
* `BUILD BROKEN` — "Run `.\gradlew.bat assembleDebug --stacktrace`, paste the first root-cause error, fix only that, re-run. No refactors."

---

## PART O — PITCH, DEMO AND SUBMISSION

### O1. Round 2 rubric → what InkForge shows
| Criterion (pts) | Evidence to show |
|---|---|
| Technical merit & feasibility (35) | pure-Kotlin vision pipeline with unit tests; CV owns geometry, AI only labels; validated JSON; fallbacks; real measurements in `TEST_LOG.md` |
| Innovation (20) | paper → level in seconds; set-of-mark labelling by an on-device vision model; handwritten rules; **voice → physics tool-calls**; rescan-to-fix |
| Business viability (20) | Print-to-Play (O3) with clear buyer, creator and classroom extensions |
| Phone readiness (15) | camera + ViewPort capture, gravity sensor tilt, haptics, light sensor theme, mic voice, 165-Hz-class display via measured refresh, offline in airplane mode, live Power Panel |
| Presentation & team video (10) | judge-draws-it live demo script (O4) |

### O2. Honest-claims table
| You may say | Only if |
|---|---|
| "Runs fully offline" | tested in Airplane mode with the model pushed (and voice tested with the offline recogniser, otherwise say typed commands) |
| "On-device vision AI (Gemma 4 E2B on GPU/CPU)" | Power Panel shows the real backend |
| "Smooth at <N> fps on a <M> Hz display" | N and M measured and logged |
| "Adaptive Director (rule-based)" | always |
| **Never say** | "NPU" (unless verified), "learns your playstyle", "165 FPS" (unless measured), "AI generates the level geometry" |

### O3. Business story (label assumptions as assumptions)
* **Print-to-Play (lead):** publishers of activity books, school notebook brands, cafés/restaurants (placemats, menus), cereal/packaging brands print a puzzle; the app turns the *printed or drawn* sheet into a playable level. Buyer = brand/publisher paying per campaign or per title; end user plays free. *(Pricing: do not invent numbers; say "to be validated with a pilot".)*
* **Creators (growth):** share levels as small files/links; packs of themes as paid add-ons.
* **Classroom (one line):** kids draw physics set-ups on paper; careful — an on-device physics-simulation project already exists in this ecosystem, so position as *creative play*, not a physics-simulation product.

### O4. Demo script (adapt to the video rules in the portal)
1. 0:00 — hook: hand a pen to a judge, they draw a course on paper in 20 s and write `MOON` in the strip.
2. Capture → numbered boxes appear; show the AI labels and the Power Panel (backend, ms, **Airplane-mode icon visible**).
3. Play with tilt + haptics; coins, spring, lava; show moon gravity from the handwritten rule.
4. Hold mic: "make the floor icy… spawn two fast enemies" → show the on-screen tool calls (`set_surface(ICE)`, `spawn_enemies(2, FAST)`).
5. Get stuck → add a bridge on paper → *Re-scan* → hero continues.
6. Show a deliberately bad sheet being handled gracefully (error message, not a crash).
7. Close with the honest numbers slide (from `TEST_LOG.md`) and the Print-to-Play business slide.

### O5. Submission checklist (Round 2)
- [ ] Notify mentor/Reskilll about the project pivot (Open Innovation: InkForge AI).
- [ ] Confirm the **exact submission cutoff** in the portal (event pages list the prototype window as 16–20 Dec 2026, evaluation 21–22 Dec, top-15 announcement 22 Dec — verify; times may be end-of-day or earlier).
- [ ] Repository link works (public or judge-accessible) with README, LICENSES, docs.
- [ ] Demo video recorded per the portal's length/format rules; Airplane mode shown on screen.
- [ ] Pitch deck ready (problem → demo → tech → business → honest metrics).
- [ ] `app-debug.apk` builds from a clean clone.

### O6. Finale readiness (26–27 Dec, 30-hour build on the loaned phone, per the event page)
* Bring pens, paper, printed samples, a USB cable, the model file on the laptop, the repo, `adb` set up.
* Install with `adb install -r`, push the model, run the Part L matrix again on the loan device; record FPS, temperature, battery.
* **No personal accounts or personal data on the loaned phone.** Do not tamper with the device-monitoring tool the organisers run (HackTracker); it records performance and device-feature usage and is scored.
* Keep the app resilient to a different RAM size, refresh rate and OS version than your dev phone.

---

## PART P — PARKED / DROPPED (DO NOT BUILD UNLESS THE HUMAN ASKS LATER)

* Multi-core "AI Playtester" with random bots (replaced by Validator + Director). *Revisit only with a real search policy and honest wording.*
* A* "rival AI" enemy (top-down only; our game is side-view).
* Any claim or use of the Q4 gaming chip, colour-temperature sensor, or NPU backend.
* Cloud APIs, `INTERNET` permission, online model download inside the app.
* OpenCV, DI frameworks, Navigation library, Room, multiplayer, screen recording, 3D.
* Audio fed directly to Gemma, MTP/speculative decoding (optional after everything else), QR/link level sharing, LAVA_CAVE theme, hero power beyond the 3 listed.

— *End of blueprint. Version 2.* —
