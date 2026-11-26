#include <jni.h>
#include <string>
#include "webp_encoder_helper.h"

namespace stickbridge {
ConversionResult convertStaticWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes
);

ConversionResult convertTgsToAnimatedWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes,
    int64_t maxDurationMs
);

ConversionResult convertWebmToAnimatedWebp(
    const std::string& inputPath,
    const std::string& outputPath,
    int initialQuality,
    int minQuality,
    int64_t maxBytes,
    int64_t maxDurationMs
);
} // namespace stickbridge

static std::string jstringToString(JNIEnv* env, jstring jstr) {
    if (!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}

static jobject toJavaResult(JNIEnv* env, const stickbridge::ConversionResult& res) {
    jclass cls = env->FindClass("com/stickbridge/converter/NativeConversionResult");
    jmethodID ctor = env->GetMethodID(cls, "<init>", "(ZIIJJLjava/lang/String;)V");
    jstring err = res.errorMessage.empty() ? nullptr : env->NewStringUTF(res.errorMessage.c_str());
    jobject obj = env->NewObject(
        cls,
        ctor,
        static_cast<jboolean>(res.success),
        static_cast<jint>(res.width),
        static_cast<jint>(res.height),
        static_cast<jlong>(res.durationMs),
        static_cast<jlong>(res.sizeBytes),
        err
    );
    if (err) env->DeleteLocalRef(err);
    env->DeleteLocalRef(cls);
    return obj;
}

extern "C" {

JNIEXPORT jobject JNICALL
Java_com_stickbridge_converter_NativeMediaBridge_nativeConvertStaticWebp(
    JNIEnv* env,
    jobject /* thiz */,
    jstring inputPath,
    jstring outputPath,
    jint initialQuality,
    jint minQuality,
    jlong maxBytes
) {
    auto res = stickbridge::convertStaticWebp(
        jstringToString(env, inputPath),
        jstringToString(env, outputPath),
        initialQuality,
        minQuality,
        maxBytes
    );
    return toJavaResult(env, res);
}

JNIEXPORT jobject JNICALL
Java_com_stickbridge_converter_NativeMediaBridge_nativeConvertTgs(
    JNIEnv* env,
    jobject /* thiz */,
    jstring inputPath,
    jstring outputPath,
    jint initialQuality,
    jint minQuality,
    jlong maxBytes,
    jlong maxDurationMs
) {
    auto res = stickbridge::convertTgsToAnimatedWebp(
        jstringToString(env, inputPath),
        jstringToString(env, outputPath),
        initialQuality,
        minQuality,
        maxBytes,
        maxDurationMs
    );
    return toJavaResult(env, res);
}

JNIEXPORT jobject JNICALL
Java_com_stickbridge_converter_NativeMediaBridge_nativeConvertWebm(
    JNIEnv* env,
    jobject /* thiz */,
    jstring inputPath,
    jstring outputPath,
    jint initialQuality,
    jint minQuality,
    jlong maxBytes,
    jlong maxDurationMs
) {
    auto res = stickbridge::convertWebmToAnimatedWebp(
        jstringToString(env, inputPath),
        jstringToString(env, outputPath),
        initialQuality,
        minQuality,
        maxBytes,
        maxDurationMs
    );
    return toJavaResult(env, res);
}

JNIEXPORT jboolean JNICALL
Java_com_stickbridge_converter_NativeMediaBridge_nativeGenerateTrayIcon(
    JNIEnv* env,
    jobject /* thiz */,
    jstring inputWebpPath,
    jstring outputPath,
    jint targetSize,
    jlong maxBytes
) {
    bool ok = stickbridge::generateTrayIconFromWebp(
        jstringToString(env, inputWebpPath),
        jstringToString(env, outputPath),
        targetSize,
        maxBytes
    );
    return static_cast<jboolean>(ok);
}

} // extern "C"
