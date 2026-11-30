"""Generates valid 16 kHz mono PCM16 WAV test files for offline smoke testing."""
import math
import os
import struct
import wave

SAMPLE_RATE = 16000


def write_pcm16_wav(path: str, duration_sec: float, freq_hz: float, amplitude: int) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    num_samples = int(SAMPLE_RATE * duration_sec)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for i in range(num_samples):
            val = int(amplitude * math.sin(2.0 * math.pi * freq_hz * (i / SAMPLE_RATE)))
            frames.extend(struct.pack("<h", max(-32768, min(32767, val))))
        wf.writeframes(bytes(frames))


if __name__ == "__main__":
    base = os.path.dirname(os.path.abspath(__file__))
    write_pcm16_wav(os.path.join(base, "silence_3s_16k.wav"), 3.0, 0.0, 0)
    write_pcm16_wav(os.path.join(base, "tone_3s_16k.wav"), 3.0, 440.0, 6000)
    print("Generated 16 kHz mono PCM16 WAV smoke-test assets in", base)
