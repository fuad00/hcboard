#include <jni.h>
#include <transcribe.h>
#include <memory>
#include <vector>
#include <cstring>

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *, void *) {
    transcribe_log_set([](transcribe_log_level, const char *, void *) {}, nullptr);
    return JNI_VERSION_1_6;
}

// The Kotlin engine mutex owns this pair for one recording, including all
// provisional passes. Destroy the session before its model on every exit.
static std::unique_ptr<transcribe_model, decltype(&transcribe_model_free)> weights(nullptr, transcribe_model_free);
static std::unique_ptr<transcribe_session, decltype(&transcribe_session_free)> decoder(nullptr, transcribe_session_free);

extern "C" JNIEXPORT void JNICALL
Java_net_matasar_keyboard_ime_GigaAm_close(JNIEnv *, jobject) {
    decoder.reset();
    weights.reset();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_net_matasar_keyboard_ime_GigaAm_open(JNIEnv *env, jobject, jstring path) {
    if (decoder || weights) return JNI_FALSE;
    try {
        transcribe_model_load_params load;
        transcribe_model_load_params_init(&load);
        load.backend = TRANSCRIBE_BACKEND_CPU;
        const char *file = env->GetStringUTFChars(path, nullptr);
        if (!file) return JNI_FALSE;
        transcribe_model *model = nullptr;
        auto status = transcribe_model_load_file(file, &load, &model);
        env->ReleaseStringUTFChars(path, file);
        if (status != TRANSCRIBE_OK) return JNI_FALSE;
        weights.reset(model);
        transcribe_session_params params;
        transcribe_session_params_init(&params);
        params.n_threads = 4;
        transcribe_session *session = nullptr;
        if (transcribe_session_init(model, &params, &session) != TRANSCRIBE_OK) return JNI_FALSE;
        decoder.reset(session);
        return JNI_TRUE;
    } catch (...) {
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_net_matasar_keyboard_ime_GigaAm_decode(JNIEnv *env, jobject, jfloatArray pcm) {
    const auto count = env->GetArrayLength(pcm);
    if (!decoder || count <= 0) return nullptr;
    try {
        auto *session = decoder.get();
        std::vector<float> samples(count);
        env->GetFloatArrayRegion(pcm, 0, count, samples.data());
        transcribe_run_params run;
        transcribe_run_params_init(&run);
        if (transcribe_run(session, samples.data(), count, &run) != TRANSCRIBE_OK) return nullptr;
        const char *text = transcribe_full_text(session);
        if (!text) return nullptr;
        const auto size = static_cast<jsize>(std::strlen(text));
        auto bytes = env->NewByteArray(size);
        if (bytes) env->SetByteArrayRegion(bytes, 0, size, reinterpret_cast<const jbyte *>(text));
        return bytes;
    } catch (...) {
        return nullptr;
    }
}
