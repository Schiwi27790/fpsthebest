package com.fpsthebest.app.capture;

/** Thin JNI bridge to Qualcomm's public GL_QCOM_frame_extrapolation entry point. */
public final class AdrenoFrameMotion {
    static {
        System.loadLibrary("afme");
    }

    private AdrenoFrameMotion() {}

    public static native boolean hasFrameExtrapolation();
    public static native boolean extrapolate(int source0, int source1, int output, float scaleFactor);
}
