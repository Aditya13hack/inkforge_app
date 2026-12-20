# InkForge AI — Test Log

Device: `realme RMX3853IN` (`arm64`, USB id `aa288ab8`)
Android version: `16`
Build: `debug` (Phase 5 hard feature freeze, `app-debug.apk` 52.27 MB)
Date: `2026-12-20`

## Automated
| Suite | Tests | Passed | Failed |
|---|---|---|---|
| `AdaptiveDirectorTest` | 2 | 2 | 0 |
| `AiJsonParserTest` | 24 | 24 | 0 |
| `CandidateFinderTest` | 2 | 2 | 0 |
| `ConnectedComponentsTest` | 2 | 2 | 0 |
| `CoordinateMapperTest` | 3 | 3 | 0 |
| `EnemySystemTest` | 4 | 4 | 0 |
| `ExampleUnitTest` | 1 | 1 | 0 |
| `GameCommandApplicationTest` | 1 | 1 | 0 |
| `GameEngineTest` | 1 | 1 | 0 |
| `HeroControllerTest` | 6 | 6 | 0 |
| `InkMaskerTest` | 3 | 3 | 0 |
| `JBox2dWorldBuilderTest` | 2 | 2 | 0 |
| `LevelBuilderAndEndToEndTest` | 2 | 2 | 0 |
| `LevelRepositoryTest` | 1 | 1 | 0 |
| `LevelValidatorTest` | 2 | 2 | 0 |
| `LightThemeHysteresisTest` | 3 | 3 | 0 |
| `RescanCarryOverTest` | 2 | 2 | 0 |
| `RuleKeywordMapperTest` | 2 | 2 | 0 |
| `SetOfMarkOverlayTest` | 1 | 1 | 0 |
| `SketchOrchestratorTest` | 3 | 3 | 0 |
| `SoundWavBuilderTest` | 1 | 1 | 0 |
| `SpawnFinderTest` | 1 | 1 | 0 |
| `SpikeAJBox2dTest` | 1 | 1 | 0 |
| `SpriteColorizerTest` | 1 | 1 | 0 |
| `TiltMapperTest` | 2 | 2 | 0 |
| `TriggerSystemTest` | 5 | 5 | 0 |
| `VoiceKeywordParserAndToolValidatorTest` | 2 | 2 | 0 |
| `WallRectBuilderTest` | 3 | 3 | 0 |
| **Total (Phase 5)** | **83** | **83** | **0** |

## Manual matrix (Part L2)
| # | Scenario | Result | Notes |
|---|---|---|---|
| 1 | Cold start → Home | PASS (Phase 1–3) | Re-verify after Phase 5 install |
| 2 | Rotate phone between both landscapes during Home/Capture/Play | pending | Verify clockwise tilt sign in both `ROTATION_90` and `ROTATION_270` |
| 3 | Camera permission denied → gallery path | pending | |
| 4 | Capture in low light | PASS (Phase 2–3) | Warning displayed on phone |
| 5 | Five real drawings (incl. 1 coloured, 1 deliberately broken, 1 empty) | partial | 1 real floor+`MOON` & 1 blank page tested; 3 more + coloured remaining |
| 6 | Model absent | PASS (Phase 0 & 3) | `MODEL_MISSING` cleanly, deterministic fallback worked |
| 7 | Model present, Airplane mode ON | pending | Needs `gemma-4-E2B-it.litertlm` pushed |
| 8 | Voice: mic granted / denied; offline recogniser / typed box | pending | `SpeechRecognizer` probe confirmed `standard=true, onDevice=true` |
| 9 | Rescan-to-fix after adding a bridge | pending | |
| 10 | 10 consecutive scans | pending | |
| 11 | 10-minute play soak | pending | Capture Power Panel snapshot |
| 12 | Pause/resume, home button, screen off/on during play | pending | |

## Real drawings (5)
| # | Drawing | Labels correct/total | Rules found | Playable? | Notes |
|---|---|---|---|---|---|
| 1 | pending | — | — | — | |
| 2 | pending | — | — | — | |
| 3 | pending | — | — | — | |
| 4 | pending | — | — | — | |
| 5 | pending | — | — | — | |

## Measurements
| Metric | Value | How measured |
|---|---|---|
| Cold start to Home | pending | |
| `analyze` ms | pending | |
| `build` ms | pending | |
| AI sketch ms (first vs warm) | pending | |
| AI voice ms | pending | |
| First-load model ms | pending | |
| Average FPS / worst frame ms | pending | |
| Measured refresh rate | pending | |
| Battery % / temp / thermal (10 min soak) | pending | |

## Phase 0 Device Spikes (`realme RMX3853IN`)
| Spike | Result | Measured Output |
|---|---|---|
| Spike A (JBox2D JVM) | PASS | `SpikeAJBox2dTest` passed |
| Spike B (ML Kit OCR, no `INTERNET`) | PASS | `Contains MOON: true`, **67 ms** |
| SpeechRecognizer probe | PASS | `standard=true`, `onDevice=true` |
| Spike C (LiteRT-LM, no model) | PASS (missing path) | `MODEL_MISSING` cleanly (model not pushed yet) |
| Spike D (CameraX capped capture) | PASS | `1920x1440`, `rot=0`, bitmap `10.5 MB`, heap `9 MB` |
| Spike E (SurfaceView FPS/Hz) | PASS | **120 FPS**, `refresh now=120Hz`, `max=120Hz`, modes `1264x2780 @ 120/60/90Hz` |

## Known issues
- Phase 1 crash found on device (`GameEngine.<init>` called `buildSnapshot()` before `phase`/`theme` initialized) — fixed and covered by `GameEngineTest`.
- Phase 2–3 quick device check (`realme RMX3853IN`, model absent fallback): Demo Sketch (CV + OCR + Play) worked with all functions; real drawing (floor + `MOON` top strip) built a playable floor with ball hero and rule chips; blank page showed error and blocked Play; low-light warning worked.
- Pending: Phase 4–5 device verification (Power Panel snapshot, `SoundPool` SFX, ambient light auto-theme, `My Levels`, `Corners`, Voice Director, Rescan-to-fix, 10-min soak), LiteRT-LM with pushed `gemma-4-E2B-it.litertlm` model, real-drawing obstacles + label accuracy ratio, Debug Stages `cv`/`ocr` timings, and explicit separate verification of clockwise tilt sign in both `ROTATION_90` and `ROTATION_270`.
