# Whisper Model Setup (Member 02)

1. Clone `whisper.cpp` into `third_party/whisper.cpp` (next to `android/`):
   ```bash
   git clone https://github.com/ggml-org/whisper.cpp.git third_party/whisper.cpp
   ```
2. Download the quantized multilingual Whisper Tiny model (`ggml-tiny-q5_1.bin`, ~32 MB):
   ```bash
   curl -L -o models/whisper/ggml-tiny-q5_1.bin \
     https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin
   ```
3. Compute its SHA-256 and pin it in `models/whisper/manifest.json` and `MainActivity.kt`:
   ```powershell
   Get-FileHash models/whisper/ggml-tiny-q5_1.bin -Algorithm SHA256
   ```
4. Push to the demo phone (never commit `.bin` model files to Git):
   ```bash
   adb shell mkdir -p /data/user/0/com.trinetra.app/files/models/whisper
   adb push models/whisper/ggml-tiny-q5_1.bin /sdcard/Download/ggml-tiny-q5_1.bin
   ```
