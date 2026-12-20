# Third-Party Licenses and Attributions

InkForge AI (`com.chanakya4code.inkforge`) uses only free/open-source libraries and on-device runtimes. No cloud APIs or `INTERNET` permission are included.

| Component | Coordinate / Source | License / Terms | Notes |
|---|---|---|---|
| Kotlin & kotlinx (`stdlib`, `serialization-json`, `coroutines`) | `org.jetbrains.kotlin`, `org.jetbrains.kotlinx` | Apache License 2.0 | Compiler/runtime, JSON contracts, coroutines |
| Jetpack Compose & AndroidX Lifecycle / Core / Activity | `androidx.compose.*`, `androidx.lifecycle.*`, `androidx.core`, `androidx.activity` | Apache License 2.0 | UI, lifecycle, Compose BOM `2026.02.01` |
| CameraX | `androidx.camera:camera-{core,camera2,lifecycle,view}:1.6.2` | Apache License 2.0 | Camera preview and capped image capture |
| JBox2D | `org.jbox2d:jbox2d-library:2.2.1.1` | zlib License | Pure JVM 2D physics (walls + hero body) |
| LiteRT-LM Android API | `com.google.ai.edge.litertlm:litertlm-android:0.21.0` | Apache License 2.0 | On-device LLM/VLM runtime (transitive `litert-gpu` / `litert-ynnpack` `2.5.0`, `gson` `2.14.0`) |
| Gemma 4 E2B model *(external, not bundled in APK/repo)* | `litert-community/gemma-4-E2B-it-litert-lm` (`gemma-4-E2B-it.litertlm`) | Gemma Terms of Use | Accepted separately by the developer on Hugging Face; pushed to device external files dir |
| ML Kit Text Recognition (bundled Latin) | `com.google.mlkit:text-recognition:16.0.1` | ML Kit Terms of Service | On-device Latin OCR for the RULES strip |
| JUnit 4 | `junit:junit:4.13.2` | Eclipse Public License 1.0 | JVM unit tests |

## Reference Material
- No code has been copied from Google AI Edge Gallery (`github.com/google-ai-edge/gallery`, Apache-2.0) in Phase 0. If any snippet is reused later, attribution will be added here.
