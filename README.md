# TRINETRA (KAVACH AI) — Offline On-Device Scam Protection

TRINETRA is a privacy-first, 100% offline Android AI agent protecting elderly individuals, children, and users with limited digital literacy from phone scams, digital arrest threats, impersonation, and OTP/financial fraud.

## Monorepo Structure

- `android/core-contracts/` — Shared typed Kotlin contracts (`TranscriptEvent`, `RiskAssessment`, `AudioEngine`, `RiskEngine`, `CallController`, `AudioStatus`).
- `android/audio-engine/` — **Member 02**: `AudioRecord` (16 kHz mono PCM16), `BoundedAudioRingBuffer` (12s max), `SilenceGate`, `ModelManifestVerifier` (pinned SHA-256), `WhisperNativeBridge` (NDK/CMake/JNI for `whisper.cpp` Tiny multilingual quantized), and `AlertAudioPlayer` (EN/HI spoken warnings with recognition pause).
- `android/risk-engine/` — Multilingual pattern & contextual risk scoring engine (`LocalRiskEngine`, `ScamPatternLibrary`).
- `android/app/` — Simulated dialer UI (`MainActivity`), `CallSessionForegroundService`, and `SimulatedCallController` (opt-in safety controller auto-disconnect).
- `models/whisper/` — Model manifest (`manifest.json`) and download/verification instructions.
- `demo-audio/` — Prerecorded 16 kHz mono PCM16 WAV generator & demo assets.
- `security-tests/` — Acceptance & security verification checklist.

## Quick Start

1. Follow `models/whisper/README.md` to clone `whisper.cpp` into `third_party/whisper.cpp` and verify `ggml-tiny-q5_1.bin` SHA-256.
2. Open `android/` in Android Studio (AGP 8.5+, NDK + CMake 3.22.1 installed, Min SDK 29).
3. Run unit tests:
   ```bash
   cd android
   ./gradlew :core-contracts:test :risk-engine:test :audio-engine:testDebugUnitTest
   ```
4. Deploy `:app` to an Android 10+ (API 29+) device and test in Airplane Mode.
