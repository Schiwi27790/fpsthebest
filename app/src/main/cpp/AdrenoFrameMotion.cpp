#include <jni.h>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>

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
