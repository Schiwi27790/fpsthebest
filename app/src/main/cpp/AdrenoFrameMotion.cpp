#include <jni.h>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <dlfcn.h>

namespace {
using PFNGLQCOMFRAMEEXTRAPOLATION = void (*)(GLuint, GLuint, GLuint, GLfloat);

PFNGLQCOMFRAMEEXTRAPOLATION getFrameExtrapolation() {
    return reinterpret_cast<PFNGLQCOMFRAMEEXTRAPOLATION>(
        eglGetProcAddress("glExtrapolateTex2DQCOM"));
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_hasFrameExtrapolation(
    JNIEnv*, jclass) {
    return getFrameExtrapolation() != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_extrapolate(
    JNIEnv*, jclass, jint source0, jint source1, jint output, jfloat scaleFactor) {
    const auto function = getFrameExtrapolation();
    if (function == nullptr || source0 <= 0 || source1 <= 0 || output <= 0 ||
        scaleFactor == 0.0f) {
        return JNI_FALSE;
    }

    while (glGetError() != GL_NO_ERROR) {}
    function(static_cast<GLuint>(source0), static_cast<GLuint>(source1),
             static_cast<GLuint>(output), scaleFactor);
    return glGetError() == GL_NO_ERROR ? JNI_TRUE : JNI_FALSE;
}

#include <dlfcn.h>

extern "C" JNIEXPORT jboolean JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_hasBloodframeApi(JNIEnv*, jclass) {
    // Verify the actual exported Bloodframe v2 entry points. Vulkan version
    // strings alone do not prove that the native backend is packaged.
    void* handle = dlopen("libbloodframe.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, "FpsTheBest",
                            "Bloodframe library unavailable: %s", dlerror());
        return JNI_FALSE;
    }
    const bool available =
        dlsym(handle, "bb_lsfg_init_v2") != nullptr &&
        dlsym(handle, "bb_lsfg_create_context") != nullptr &&
        dlsym(handle, "bb_lsfg_present") != nullptr &&
        dlsym(handle, "bb_lsfg_destroy_context") != nullptr &&
        dlsym(handle, "bb_lsfg_shutdown") != nullptr;
    dlclose(handle);
    return available ? JNI_TRUE : JNI_FALSE;
}
