# Security & Acceptance Test Checklist (Member 02)

- [ ] **Airplane mode transcription**: Transcribe bundled 16 kHz WAV samples and live speech with Wi-Fi + mobile data disabled.
- [ ] **No INTERNET permission**: Verify `android/app/src/main/AndroidManifest.xml` contains no `android.permission.INTERNET`.
- [ ] **Permission denial & revocation**: Deny `RECORD_AUDIO` and revoke mid-session; verify `AudioStatus.Error` is emitted and capture stops cleanly.
- [ ] **Long silence & 5-minute call**: Run 5-minute session; verify `SilenceGate` skips silent chunks and `BoundedAudioRingBuffer` caps memory at 12s (192,000 samples).
- [ ] **Corrupt model rejection**: Modify 1 byte of `ggml-tiny-q5_1.bin`; verify `ModelManifestVerifier` rejects it before JNI `nativeInitContext`.
- [ ] **JNI boundary validation**: Pass invalid sample rate (!= 16000) or length (> 15s); verify JNI rejects with `ERR:INVALID_*`.
- [ ] **No recursive alert loop**: Trigger `AlertAudioPlayer.playWarning()`; verify `OfflineAudioEngine` enters `AudioStatus.PausedForAlert` and clears ring buffer.
- [ ] **No raw audio persistence**: Verify zero `.wav` / `.pcm` files are written by the app during live capture.
