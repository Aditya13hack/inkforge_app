# InkForge AI

**Turn any hand-drawn paper sketch into a playable offline 2D physics game on Android.**

Draw a course on plain paper, optionally write a rule word (`MOON`, `ICE`, `BOUNCY`, `DOUBLE`, etc.) in the top strip, snap it with the camera, and play immediately with tilt controls, haptics, procedural SFX, live voice/typed physics commands, and rescan-to-fix — with **no `INTERNET` permission** and **no cloud APIs**.

> **Honest scope:** Computer vision owns all geometry (pure-Kotlin ink masking, connected components, wall rectangles, spawn/goal placement, and sprite cutting). On-device **Gemma 4 E2B** via LiteRT-LM only proposes small validated JSON labels, rule tags, voice tool-calls, and mission text — and every AI feature falls back deterministically to rules/keywords/typed input when the model file is missing, slow, or returns invalid output.

---

## Key Features (Blueprint v2)
- **Zero-network architecture:** `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are explicitly stripped from the merged manifest (`tools:node="remove"`) and verified per build.
- **Pure-Kotlin CV pipeline:** perspective warp (`1280×720`), block-max background normalisation, ink + colour HSV masking, connected-component labelling, candidate filtering, wall rect merging, flood-fill sprite colouriser (zero AI), and safe spawn/goal placement.
- **Handwritten rule strip OCR:** bundled on-device ML Kit Latin OCR (`com.google.mlkit:text-recognition:16.0.1`) reading the top 86 px `RULES` strip.
- **Set-of-Mark on-device AI (`litertlm-android:0.21.0`):** `LiteRtEngineHolder` + `LiteRtGemmaCompiler` run on a dedicated single AI executor (GPU with automatic CPU fallback), strictly validating and clamping JSON outputs with deterministic fallback (`FallbackRuleCompiler`).
- **6-screen Compose flow + JBox2D physics (`120 Hz` fixed step):** Home → Capture (CameraX capped `ViewPort` + gallery picker + Demo Sketch) → Processing → Review (*Compile & Verify* with tap-to-relabel, tap-to-place goal, rule chips, theme/power chips, and *Corners* 4-handle perspective adjuster) → Play (`SurfaceView` + 2-layer tilt parallax + pre-baked `NEON_NIGHT` blur glow + pooled particles) → Result.
- **Voice Director (hold-to-talk + typed fallback):** on-device `SpeechRecognizer` (when available) or typed dialog → validated tool-calls (`set_gravity`, `set_surface`, `spawn_enemies`, etc.).
- **Rescan-to-fix:** redraw a bridge or edit your sketch mid-run and carry over coins, deaths, rules, theme override, and last grounded spawn position.
- **Adaptive Director (rule-based):** deterministic pacing & hint triggers (no claims of "learning your playstyle").
- **Hardware polish:** gravity/accelerometer tilt (auto-rotated for `ROTATION_90`/`ROTATION_270`, touch fallback if missing), rate-limited haptics, ambient-light theme hysteresis (`AUTO | DAY | NIGHT`), procedural 16-bit mono WAV SFX via `SoundPool`, local `My Levels` persistence (`filesDir/levels/<id>/`), and a collapsible **Phone Power Panel** showing **measured values only** with one-tap clipboard export.

---

## Architecture

```text
Paper Sketch / Gallery / Demo Sketch
        │
        ▼
[CameraX Capture] ──► [PerspectiveWarper 1280×720]
        │
        ├─► [Pure-Kotlin CV Pipeline] ──► InkMask / Components / WallRects / Colour Objects / Sprites
        ├─► [ML Kit Bundled OCR]      ──► RULES strip text ──► RuleKeywordMapper
        └─► [SetOfMarkOverlay JPEG]   ──► [LiteRT-LM Gemma 4 E2B (AI Executor)]
                                            │ (timeout / missing / invalid JSON)
                                            ▼
                                     [FallbackRuleCompiler]
        │
        ▼
[CompileVerifyScreen (Review)] ──► Tap boxes / rules / goal / Corners ──► Autosave to My Levels
        │
        ▼
[GameEngine (Fixed 1/120 s JBox2D)] ◄── GameCommand queue ◄── [VoiceDirector / AdaptiveDirector (rule-based)]
        │                                                       (SpeechRecognizer or Typed Dialog)
        ▼
[GameSurfaceView + Renderer] ──► Parallax + NEON_NIGHT glow + ALPHA_8 ink + SoundPool + Haptics + Power Panel
```

---

## Build, Test & Install (Windows PowerShell)

No permanent env vars are required; set `JAVA_HOME` and `ANDROID_HOME` per shell if not already configured:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat testDebugUnitTest assembleDebug --console=plain
```

Install the debug APK (`app\build\outputs\apk\debug\app-debug.apk`) with your phone unlocked and USB debugging enabled:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

Or click **Run ▶** directly in Android Studio.

---

## Optional: Push the On-Device Model (`gemma-4-E2B-it.litertlm`)

The model is **never bundled** in this repository or APK. To enable real Gemma 4 E2B vision/voice labelling:

1. Accept the Gemma Terms of Use on Hugging Face and download `gemma-4-E2B-it.litertlm` from `litert-community/gemma-4-E2B-it-litert-lm`.
2. Push it to the app's external files directory:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb shell mkdir -p /storage/emulated/0/Android/data/com.chanakya4code.inkforge/files/models
& $adb push D:\models\gemma-4-E2B-it.litertlm /storage/emulated/0/Android/data/com.chanakya4code.inkforge/files/models/gemma-4-E2B-it.litertlm
```

Without the model file, the app reports `MODEL_MISSING` cleanly and runs in full deterministic fallback mode.

---

## Measured Numbers (Real Device Only)

Recorded on **`realme RMX3853IN` (Android 16, `arm64`)**:
- **ML Kit bundled OCR (no `INTERNET` permission):** `"MOON"` detected in **67 ms**
- **`SpeechRecognizer` probe:** `standard=true`, `onDevice=true`
- **CameraX capped capture:** `1920×1440`, `rot=0`, bitmap `10.5 MB`, heap `9 MB`
- **`SurfaceView` measured render:** **120 FPS** on a **120 Hz** display (`1264×2780 @ 120/90/60 Hz`)
- **LiteRT-LM model-present GPU/CPU timings, Airplane mode end-to-end, and 10-min soak:** pending on-device verification (see [docs/TEST_LOG.md](docs/TEST_LOG.md)).

---

## Honest Claims & Current Status

- **"Runs fully offline"** — code has zero `INTERNET` / `ACCESS_NETWORK_STATE` permissions; full Airplane-mode verification **with model pushed** and offline voice pack is tracked as pending in `docs/TEST_LOG.md`.
- **"On-device vision AI (Gemma 4 E2B on GPU/CPU)"** — integrated and unit-tested against validated schemas; live device backend readout requires pushing `gemma-4-E2B-it.litertlm`.
- **"Adaptive Director (rule-based)"** — deterministic thresholds only (never described as "learns your playstyle").
- **No "NPU" claims, no "165 FPS" claims, and no "AI generates level geometry" claims.**

---

## Project Docs
- [docs/TEST_LOG.md](docs/TEST_LOG.md) — automated test counts, device spikes, and pending manual matrix
- [docs/VERIFIED_APIS.md](docs/VERIFIED_APIS.md) — every verified external API and SDK symbol
- [docs/PROGRESS.md](docs/PROGRESS.md) — phase-by-phase progress log and known deviations
- [LICENSES.md](LICENSES.md) — third-party licenses and attributions
- [INKFORGE_MASTER_BLUEPRINT.md](INKFORGE_MASTER_BLUEPRINT.md) — source-of-truth v2 specification
