# InkForge AI — Test Log

Device: `realme RMX3853IN` (`arm64`, USB id `aa288ab8`)
Android version: `16`
Build: `debug` (commit `2d11be9` + Phase 1 `GameEngine` init-order fix)
Date: `2026-12-20`

## Automated
| Suite | Tests | Passed | Failed |
|---|---|---|---|
| `AiJsonParserTest` | 24 | 24 | 0 |
| `CandidateFinderTest` | 2 | 2 | 0 |
| `ConnectedComponentsTest` | 2 | 2 | 0 |
| `CoordinateMapperTest` | 3 | 3 | 0 |
| `EnemySystemTest` | 4 | 4 | 0 |
| `ExampleUnitTest` | 1 | 1 | 0 |
| `GameEngineTest` | 1 | 1 | 0 |
| `HeroControllerTest` | 6 | 6 | 0 |
| `InkMaskerTest` | 3 | 3 | 0 |
| `JBox2dWorldBuilderTest` | 2 | 2 | 0 |
| `LevelBuilderAndEndToEndTest` | 2 | 2 | 0 |
| `LevelValidatorTest` | 2 | 2 | 0 |
| `RuleKeywordMapperTest` | 2 | 2 | 0 |
| `SetOfMarkOverlayTest` | 1 | 1 | 0 |
| `SketchOrchestratorTest` | 3 | 3 | 0 |
| `SpawnFinderTest` | 1 | 1 | 0 |
| `SpikeAJBox2dTest` | 1 | 1 | 0 |
| `TiltMapperTest` | 2 | 2 | 0 |
| `TriggerSystemTest` | 5 | 5 | 0 |
| `VoiceKeywordParserAndToolValidatorTest` | 2 | 2 | 0 |
| `WallRectBuilderTest` | 3 | 3 | 0 |
| **Total (Phase 3)** | **72** | **72** | **0** |

## Manual matrix (Part L2)
| # | Scenario | Result | Notes |
|---|---|---|---|
| 1 | Cold start → Home | pending | phone not connected |
| 2 | Rotate phone between both landscapes during Home/Capture/Play | pending | |
| 3 | Camera permission denied → gallery path | pending | |
| 4 | Capture in low light | pending | |
| 5 | Five real drawings (incl. 1 coloured, 1 deliberately broken, 1 empty) | pending | |
| 6 | Model absent | pending | |
| 7 | Model present, Airplane mode ON | pending | |
| 8 | Voice: mic granted / denied; offline recogniser / typed box | pending | |
| 9 | Rescan-to-fix after adding a bridge | pending | |
| 10 | 10 consecutive scans | pending | |
| 11 | 10-minute play soak | pending | |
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
- Pending: LiteRT-LM with pushed `gemma-4-E2B-it.litertlm` model, real-drawing obstacles + label accuracy ratio, Debug Stages `cv`/`ocr` timings, and explicit separate verification of clockwise tilt sign in both `ROTATION_90` and `ROTATION_270`.
