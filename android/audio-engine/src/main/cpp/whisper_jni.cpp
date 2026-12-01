#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <string>
#include <vector>

#if HAS_WHISPER_CPP
#include "whisper.h"
#endif

#define LOG_TAG "TrinetraWhisperJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
constexpr int kExpectedSampleRate = 16000;
constexpr jsize kMinChunkSamples = 1600;       // 100 ms minimum
constexpr jsize kMaxChunkSamples = 16000 * 15; // 15 seconds hard bound
constexpr int kMinThreads = 1;
constexpr int kMaxThreads = 4;

struct NativeWhisperHolder {
#if HAS_WHISPER_CPP
    whisper_context* ctx = nullptr;
#endif
    int threads = 2;
    bool valid = false;
};
} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_trinetra_audio_WhisperNativeBridge_nativeInitContext(
        JNIEnv* env,
        jobject /* thiz */,
        jstring modelPath,
        jint numThreads) {
    if (modelPath == nullptr) {
        LOGE("nativeInitContext rejected null modelPath");
        return 0L;
    }

    const char* pathChars = env->GetStringUTFChars(modelPath, nullptr);
    if (pathChars == nullptr) {
        return 0L;
    }
    std::string pathStr(pathChars);
    env->ReleaseStringUTFChars(modelPath, pathChars);

    int clampedThreads = std::max(kMinThreads, std::min(static_cast<int>(numThreads), kMaxThreads));
    auto* holder = new NativeWhisperHolder();
    holder->threads = clampedThreads;

#if HAS_WHISPER_CPP
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false; // CPU-only deterministic mobile inference
    holder->ctx = whisper_init_from_file_with_params(pathStr.c_str(), cparams);
    if (holder->ctx == nullptr) {
        LOGE("Failed to load whisper model from %s", pathStr.c_str());
        delete holder;
        return 0L;
    }
    holder->valid = true;
    LOGI("Loaded whisper.cpp model (%d threads)", clampedThreads);
#else
    holder->valid = true;
    LOGW("whisper.cpp sources not linked; initialized JNI validation stub for %s", pathStr.c_str());
#endif

    return reinterpret_cast<jlong>(holder);
}

JNIEXPORT jstring JNICALL
Java_com_trinetra_audio_WhisperNativeBridge_nativeTranscribePcm16(
        JNIEnv* env,
        jobject /* thiz */,
        jlong handle,
        jshortArray pcmSamples,
        jint sampleRate) {
    if (handle == 0L || pcmSamples == nullptr) {
        LOGE("nativeTranscribePcm16: invalid handle or null pcmSamples");
        return env->NewStringUTF("ERR:INVALID_ARGS");
    }

    if (sampleRate != kExpectedSampleRate) {
        LOGE("nativeTranscribePcm16: invalid sample rate %d (expected 16000)", sampleRate);
        return env->NewStringUTF("ERR:INVALID_SAMPLE_RATE");
    }

    const jsize length = env->GetArrayLength(pcmSamples);
    if (length < kMinChunkSamples || length > kMaxChunkSamples) {
        LOGE("nativeTranscribePcm16: invalid sample count %d", length);
        return env->NewStringUTF("ERR:INVALID_LENGTH");
    }

    auto* holder = reinterpret_cast<NativeWhisperHolder*>(handle);
    if (!holder->valid) {
        return env->NewStringUTF("ERR:INVALID_CONTEXT");
    }

    std::vector<jshort> pcm(static_cast<size_t>(length));
    env->GetShortArrayRegion(pcmSamples, 0, length, pcm.data());

    // Convert PCM16 [-32768, 32767] to normalized float [-1.0f, 1.0f]
    std::vector<float> floatSamples(static_cast<size_t>(length));
    float maxAbs = 0.0f;
    for (jsize i = 0; i < length; ++i) {
        float s = static_cast<float>(pcm[static_cast<size_t>(i)]) / 32768.0f;
        floatSamples[static_cast<size_t>(i)] = s;
        float a = std::abs(s);
        if (a > maxAbs) maxAbs = a;
    }

    // Bounded software AGC: boost quiet mics (e.g. emulator virtual mic) up to 16x targeting 0.65 peak
    if (maxAbs > 0.002f && maxAbs < 0.45f) {
        float gain = std::min(16.0f, 0.65f / maxAbs);
        for (jsize i = 0; i < length; ++i) {
            floatSamples[static_cast<size_t>(i)] = std::max(-1.0f, std::min(1.0f, floatSamples[static_cast<size_t>(i)] * gain));
        }
    }

#if HAS_WHISPER_CPP
    if (holder->ctx == nullptr) {
        return env->NewStringUTF("ERR:NULL_CTX");
    }

    whisper_full_params wparams = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wparams.n_threads = holder->threads;
    wparams.translate = false;
    wparams.language = "en"; // Fast single-pass English/Hinglish decoding
    wparams.audio_ctx = 192;  // 3.84s window for 2.5s chunks (2x faster than 384)
    wparams.max_tokens = 48;  // Cap decoder tokens per 2.5s chunk
    wparams.greedy.best_of = 1;
    wparams.no_context = true;
    wparams.no_timestamps = true;
    wparams.single_segment = true;
    wparams.suppress_blank = true;
    wparams.print_progress = false;
    wparams.print_realtime = false;
    wparams.print_timestamps = false;

    const int rc = whisper_full(holder->ctx, wparams, floatSamples.data(), static_cast<int>(length));
    if (rc != 0) {
        LOGE("whisper_full failed with code %d", rc);
        return env->NewStringUTF("ERR:INFERENCE_FAILED");
    }

    std::string detectedLang = "en";
    const int langId = whisper_full_lang_id(holder->ctx);
    if (langId >= 0) {
        const char* langStr = whisper_lang_str(langId);
        if (langStr != nullptr) {
            detectedLang = langStr;
        }
    }

    std::string transcript;
    const int nSegments = whisper_full_n_segments(holder->ctx);
    for (int i = 0; i < nSegments; ++i) {
        const char* segText = whisper_full_get_segment_text(holder->ctx, i);
        if (segText != nullptr) {
            transcript += segText;
        }
    }

    std::string payload = "OK|" + detectedLang + "|" + transcript;
    return env->NewStringUTF(payload.c_str());
#else
    // Native library not linked with whisper.cpp yet; return empty OK so Kotlin layer
    // can handle gracefully or use demo-audio metadata fallback in smoke tests.
    return env->NewStringUTF("OK|en|");
#endif
}

JNIEXPORT void JNICALL
Java_com_trinetra_audio_WhisperNativeBridge_nativeReleaseContext(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong handle) {
    if (handle == 0L) {
        return;
    }
    auto* holder = reinterpret_cast<NativeWhisperHolder*>(handle);
#if HAS_WHISPER_CPP
    if (holder->ctx != nullptr) {
        whisper_free(holder->ctx);
        holder->ctx = nullptr;
    }
#endif
    holder->valid = false;
    delete holder;
    LOGI("Released native whisper context");
}

} // extern "C"
