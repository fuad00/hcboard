#include <jni.h>
#include <transcribe.h>
#include <transcribe/parakeet.h>
#include <string>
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
Java_net_matasar_keyboard_ime_SpeechEngine_close(JNIEnv *, jobject) {
    decoder.reset();
    weights.reset();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_net_matasar_keyboard_ime_SpeechEngine_open(JNIEnv *env, jobject, jstring path) {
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
Java_net_matasar_keyboard_ime_SpeechEngine_decode(JNIEnv *env, jobject, jfloatArray pcm) {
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


// The stream copies both extensions on begin. Pass UTF-8 bytes instead of
// JNI modified UTF-8 so that non-ASCII aliases survive unchanged.
static bool strings(JNIEnv *env, jobjectArray source, std::vector<std::string>& data,
                    std::vector<const char *>& pointers) {
    const auto n = env->GetArrayLength(source);
    data.resize(n);
    for (int i = 0; i < n; ++i) {
        auto bytes = static_cast<jbyteArray>(env->GetObjectArrayElement(source, i));
        if (!bytes) return false;
        const auto size = env->GetArrayLength(bytes);
        data[i].resize(size);
        env->GetByteArrayRegion(bytes, 0, size, reinterpret_cast<jbyte *>(&data[i][0]));
        env->DeleteLocalRef(bytes);
        if (env->ExceptionCheck()) return false;
        pointers.push_back(data[i].c_str());
    }
    return true;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_net_matasar_keyboard_ime_SpeechEngine_begin(JNIEnv *env, jobject, jobjectArray terms,
                                                 jobjectArray aliases, jintArray owners) {
    if (!decoder) return JNI_FALSE;
    try {
        transcribe_stream_reset(decoder.get());
        transcribe_run_params run;
        transcribe_run_params_init(&run);
        transcribe_parakeet_vocabulary_ext bias;
        transcribe_parakeet_vocabulary_ext_init(&bias);
        std::vector<std::string> names, spellings;
        std::vector<const char *> words, sounds;
        if (!strings(env, terms, names, words) || !strings(env, aliases, spellings, sounds)) return JNI_FALSE;
        std::vector<int32_t> indices(sounds.size());
        if (env->GetArrayLength(owners) != static_cast<jsize>(indices.size())) return JNI_FALSE;
        if (!indices.empty()) env->GetIntArrayRegion(owners, 0, indices.size(), indices.data());
        if (!words.empty()) {
            run.vocabulary = words.data();
            run.n_vocabulary = words.size();
            bias.boost = 1.5f;
            bias.sounds_like = sounds.data();
            bias.sounds_like_term = indices.data();
            bias.n_sounds_like = sounds.size();
            run.family = &bias.ext;
        }
        transcribe_stream_params stream;
        transcribe_stream_params_init(&stream);
        transcribe_parakeet_buffered_stream_ext window;
        transcribe_parakeet_buffered_stream_ext_init(&window);
        window.left_ms = 1600;
        window.chunk_ms = 800;
        window.right_ms = 320;
        stream.family = &window.ext;
        return transcribe_stream_begin(decoder.get(), &run, &stream) == TRANSCRIBE_OK;
    } catch (...) {
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_net_matasar_keyboard_ime_SpeechEngine_feed(JNIEnv *env, jobject, jfloatArray pcm, jboolean finish) {
    if (!decoder) return nullptr;
    try {
        auto *s = decoder.get();
        const auto count = env->GetArrayLength(pcm);
        if (count > 0) {
            std::vector<float> samples(count);
            env->GetFloatArrayRegion(pcm, 0, count, samples.data());
            if (transcribe_stream_feed(s, samples.data(), count, nullptr) != TRANSCRIBE_OK) return nullptr;
        }
        if (finish && transcribe_stream_finalize(s, nullptr) != TRANSCRIBE_OK) return nullptr;
        transcribe_stream_text text;
        transcribe_stream_text_init(&text);
        if (transcribe_stream_get_text(s, &text) != TRANSCRIBE_OK) return nullptr;
        const auto size = static_cast<jsize>(text.full_text_bytes);
        auto bytes = env->NewByteArray(size);
        if (bytes && size) env->SetByteArrayRegion(bytes, 0, size, reinterpret_cast<const jbyte *>(text.full_text));
        return bytes;
    } catch (...) {
        return nullptr;
    }
}
