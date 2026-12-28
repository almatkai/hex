#include <jni.h>
#include <android/log.h>
#include <cerrno>
#include <pthread.h>
#include <sched.h>
#include <sys/prctl.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <string>
#include <vector>

// Russian and Kazakh dictation: TinyASR (GPL-3.0-or-later) behind rust/src/lib.rs, on the CPU, from the files ModelStore
// verified. The library is loaded the first time a downloaded model is used.

struct hextiny_models;
extern "C" {
hextiny_models *hextiny_load(const char *asr, const char *vad, uint32_t threads);
void hextiny_free(hextiny_models *models);
bool hextiny_decode(const hextiny_models *models, const char *lang, const float *pcm, size_t count, uint32_t beam,
                    const char *const *hints, size_t hint_count, bool (*stop)(void *),
                    void (*write)(void *, const uint8_t *, size_t), void *user);

// Rust's standard library names its threads with prctl(PR_SET_NAME). prctl can also hand the process to a tracer, so
// check-imports.cmake refuses a library that imports it. The linker sends that one call here (--wrap=prctl): naming
// goes through pthread_setname_np, and anything else fails, so this library cannot reach the real prctl at all.
int __wrap_prctl(int option, unsigned long name, unsigned long, unsigned long, unsigned long) {
    if (option == PR_SET_NAME) return pthread_setname_np(pthread_self(), reinterpret_cast<const char *>(name)) == 0 ? 0 : -1;
    errno = EINVAL;
    return -1;
}
}

// The dictation the person discarded, by MicCapture's job number, as in hexspeech.cpp: asked before each piece.
static std::atomic<jlong> abandoned{0};

namespace {
/** Keeps the calling thread on the cores [mask] names while it lives; the recognizer's own threads start from it and
 * inherit them. 0: no restriction, and also what a kernel that refuses leaves. */
class OnCores {
public:
    explicit OnCores(jlong mask) {
        if (mask == 0 || sched_getaffinity(0, sizeof before, &before) != 0) return;
        cpu_set_t wanted;
        CPU_ZERO(&wanted);
        for (int core = 0; core < 64; ++core) if (mask & (1LL << core)) CPU_SET(core, &wanted);
        pinned = sched_setaffinity(0, sizeof wanted, &wanted) == 0;
    }
    ~OnCores() { if (pinned) sched_setaffinity(0, sizeof before, &before); }
    OnCores(const OnCores &) = delete;
    OnCores &operator=(const OnCores &) = delete;
private:
    cpu_set_t before;
    bool pinned = false;
};

struct Run { jlong job; std::string text; };
}

extern "C" JNIEXPORT jlong JNICALL
Java_ly_anoma_hex_speech_Tiny_load(JNIEnv *env, jobject, jstring model, jstring vad, jint threads) {
    const char *asr = env->GetStringUTFChars(model, nullptr);
    if (!asr) return 0;
    const char *detector = env->GetStringUTFChars(vad, nullptr);
    hextiny_models *models = detector ? hextiny_load(asr, detector, static_cast<uint32_t>(std::clamp<int>(threads, 1, 4))) : nullptr;
    if (detector) env->ReleaseStringUTFChars(vad, detector);
    env->ReleaseStringUTFChars(model, asr);
    return reinterpret_cast<jlong>(models);
}

extern "C" JNIEXPORT void JNICALL
Java_ly_anoma_hex_speech_Tiny_free(JNIEnv *, jobject, jlong handle) {
    hextiny_free(reinterpret_cast<hextiny_models *>(handle));
}

extern "C" JNIEXPORT void JNICALL
Java_ly_anoma_hex_speech_Tiny_abort(JNIEnv *, jobject, jlong job) { abandoned.store(job); }

extern "C" JNIEXPORT jbyteArray JNICALL
Java_ly_anoma_hex_speech_Tiny_decode(JNIEnv *env, jobject, jlong handle, jstring language, jshortArray samples, jint count,
                                      jint beam, jobjectArray vocabulary, jlong fastCores, jlong job) {
    const auto models = reinterpret_cast<const hextiny_models *>(handle);
    if (!models || count < 1 || count > env->GetArrayLength(samples)) return nullptr;
    std::vector<float> pcm(count);
    jshort page[2048];
    for (int i = 0; i < count; i += 2048) {
        const int n = std::min(2048, count - i);
        env->GetShortArrayRegion(samples, i, n, page);
        if (env->ExceptionCheck()) return nullptr;
        for (int j = 0; j < n; ++j) pcm[i + j] = page[j] / 32768.0f;
    }
    // Bytes, not JNI's modified UTF-8: a term may hold any character.
    std::vector<std::string> terms;
    const jsize n = vocabulary ? env->GetArrayLength(vocabulary) : 0;
    for (jsize i = 0; i < n; ++i) {
        auto term = static_cast<jbyteArray>(env->GetObjectArrayElement(vocabulary, i));
        if (!term) continue;
        std::string bytes(static_cast<size_t>(env->GetArrayLength(term)), '\0');
        env->GetByteArrayRegion(term, 0, static_cast<jsize>(bytes.size()), reinterpret_cast<jbyte *>(bytes.data()));
        env->DeleteLocalRef(term);
        if (env->ExceptionCheck()) return nullptr;
        terms.push_back(std::move(bytes));
    }
    std::vector<const char *> hints;
    for (const auto &term : terms) hints.push_back(term.c_str());
    const char *lang = env->GetStringUTFChars(language, nullptr);
    if (!lang) return nullptr;
    Run run{job, {}};
#ifndef NDEBUG
    const auto started = std::chrono::steady_clock::now();
#endif
    bool done;
    {
        OnCores cores(fastCores);
        done = hextiny_decode(models, lang, pcm.data(), pcm.size(), static_cast<uint32_t>(std::max<jint>(beam, 1)), hints.data(), hints.size(),
            [](void *user) { return abandoned.load() == static_cast<Run *>(user)->job; },
            [](void *user, const uint8_t *text, size_t size) {
                static_cast<Run *>(user)->text.assign(reinterpret_cast<const char *>(text), size);
            }, &run);
    }
    env->ReleaseStringUTFChars(language, lang);
#ifndef NDEBUG
    // As hexspeech.cpp's line: the engine and outcome only, never audio or words.
    const auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now() - started).count();
    __android_log_print(ANDROID_LOG_DEBUG, "HexSpeech", "own model %s in %lld ms, %d samples, beam %d, %d terms",
                        done ? run.text.empty() ? "empty" : "complete" : "failed or abandoned",
                        static_cast<long long>(ms), count, beam, static_cast<int>(terms.size()));
#endif
    if (!done) return nullptr;
    auto result = env->NewByteArray(static_cast<jsize>(run.text.size()));
    if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(run.text.size()), reinterpret_cast<const jbyte *>(run.text.data()));
    return result;
}
