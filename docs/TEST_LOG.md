# InkForge AI — Test Log

Device: `<not connected yet>`
Android version: `<pending>`
Build: `<debug apk sha/commit — pending>`
Date: `2026-12-20`

## Automated
| Suite | Tests | Passed | Failed |
|---|---|---|---|
| `ExampleUnitTest` | 1 | 1 | 0 |
| `SpikeAJBox2dTest` | 1 | 1 | 0 |
| `CoordinateMapperTest` | 3 | 3 | 0 |
| `JBox2dWorldBuilderTest` | 2 | 2 | 0 |
| `HeroControllerTest` | 6 | 6 | 0 |
| `TriggerSystemTest` | 5 | 5 | 0 |
| `EnemySystemTest` | 4 | 4 | 0 |
| `TiltMapperTest` | 2 | 2 | 0 |
| **Total (Phase 1)** | **24** | **24** | **0** |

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

## Known issues
- Physical phone not connected during Phases 0–1; Spikes B–E, tilt sign direction in `ROTATION_90`/`ROTATION_270`, haptics, display refresh modes, and `lockHardwareCanvas()` have not yet been executed on hardware.
