// Jembatan JNI untuk menjalankan Node.js (nodejs-mobile) di dalam proses aplikasi.
// node::Start hanya bisa dipanggil sekali per proses dan memblokir sampai Node berhenti.

#include <jni.h>
#include <pthread.h>
#include <unistd.h>
#include <android/log.h>

#include <atomic>
#include <string>
#include <vector>

#include "node.h"

#define LOG_TAG "NayzeNode"

static JavaVM* g_vm = nullptr;
static jclass g_nodeClass = nullptr;
static jmethodID g_onLog = nullptr;
static std::atomic<bool> g_started{false};

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    g_vm = vm;
    return JNI_VERSION_1_6;
}

// Hanya karakter ASCII yang dikirim ke Java, agar NewStringUTF tidak gagal.
static std::string sanitize(const std::string& in) {
    std::string out;
    out.reserve(in.size());
    for (unsigned char c : in) {
        out.push_back(c < 0x80 ? static_cast<char>(c) : '?');
    }
    return out;
}

static void emitLog(const std::string& raw) {
    __android_log_write(ANDROID_LOG_INFO, LOG_TAG, raw.c_str());
    if (g_vm == nullptr || g_nodeClass == nullptr || g_onLog == nullptr) return;

    JNIEnv* env = nullptr;
    bool attached = false;
    if (g_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) {
        if (g_vm->AttachCurrentThread(&env, nullptr) != JNI_OK) return;
        attached = true;
    }
    std::string safe = sanitize(raw);
    jstring js = env->NewStringUTF(safe.c_str());
    env->CallStaticVoidMethod(g_nodeClass, g_onLog, js);
    env->DeleteLocalRef(js);
    if (env->ExceptionCheck()) env->ExceptionClear();
    if (attached) g_vm->DetachCurrentThread();
}

static void* readerLoop(void* arg) {
    int fd = static_cast<int>(reinterpret_cast<intptr_t>(arg));
    std::string buffer;
    char chunk[1024];
    ssize_t n;
    while ((n = read(fd, chunk, sizeof(chunk))) > 0) {
        for (ssize_t i = 0; i < n; i++) {
            if (chunk[i] == '\n') {
                emitLog(buffer);
                buffer.clear();
            } else {
                buffer.push_back(chunk[i]);
            }
        }
    }
    if (!buffer.empty()) emitLog(buffer);
    return nullptr;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_nayze_studio_runtime_NodeNative_startNode(JNIEnv* env, jclass, jobjectArray jargs) {
    bool expected = false;
    if (!g_started.compare_exchange_strong(expected, true)) {
        return -2;  // Node sudah pernah dijalankan di proses ini
    }

    jclass local = env->FindClass("com/nayze/studio/runtime/NodeNative");
    if (local == nullptr) {
        g_started = false;
        return -3;
    }
    g_nodeClass = static_cast<jclass>(env->NewGlobalRef(local));
    g_onLog = env->GetStaticMethodID(g_nodeClass, "onLog", "(Ljava/lang/String;)V");

    // Alihkan stdout dan stderr Node ke pipe agar bisa tampil di tab Console.
    int fds[2];
    if (pipe(fds) != 0) {
        g_started = false;
        return -4;
    }
    dup2(fds[1], STDOUT_FILENO);
    dup2(fds[1], STDERR_FILENO);
    pthread_t reader;
    pthread_create(&reader, nullptr, readerLoop, reinterpret_cast<void*>(static_cast<intptr_t>(fds[0])));
    pthread_detach(reader);

    jsize count = env->GetArrayLength(jargs);
    std::vector<std::string> storage;
    storage.reserve(count);
    for (jsize i = 0; i < count; i++) {
        jstring item = static_cast<jstring>(env->GetObjectArrayElement(jargs, i));
        const char* chars = env->GetStringUTFChars(item, nullptr);
        storage.emplace_back(chars);
        env->ReleaseStringUTFChars(item, chars);
        env->DeleteLocalRef(item);
    }
    std::vector<char*> argv;
    argv.reserve(storage.size() + 1);
    for (auto& s : storage) argv.push_back(&s[0]);
    argv.push_back(nullptr);

    // Blok sampai Node berhenti.
    int code = node::Start(static_cast<int>(storage.size()), argv.data());
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "node::Start selesai dengan kode %d", code);
    return code;
}
