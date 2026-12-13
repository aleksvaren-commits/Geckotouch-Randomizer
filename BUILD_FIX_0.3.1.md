# Geckotouch Randomizer 0.3.1 — Sherpa-ONNX dependency fix

This patch replaces the invalid Maven coordinate
`com.k2fsa.sherpa.onnx:sherpa-onnx-android:2.0.3` with the JitPack coordinate
used by the Sherpa-ONNX Android Java/Kotlin documentation:
`com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.3`.

The project already declares JitPack in `settings.gradle.kts`.

## Apply

Upload the contents of this folder to the repository root, replacing files with the same paths. Then run GitHub Actions again.

This patch addresses the exact dependency-resolution error in the supplied log. It does not claim that later compilation or runtime issues have already been tested. If the next Actions run fails, send the complete new error log.
