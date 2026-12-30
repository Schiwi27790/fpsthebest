package com.fpsthebest.app.capture;

/** Thin JNI bridge to Qualcomm's public GL_QCOM_frame_extrapolation entry point. */
public final class AdrenoFrameMotion {
    static {
        System.loadLibrary("afme");
    }

    private AdrenoFrameMotion() {}

    public static native boolean hasFrameExtrapolation();

    /** True only when the linked Bloodframe v2 C API can be loaded. */
    public static native boolean hasBloodframeApi();

    /** Initializes the experimental MAKO Vulkan backend; READY does not mean frames are flowing. */
    public static native String initializeBloodframe(String verifiedModelDirectory);

    public static native void shutdownBloodframe();

    public static native void resetBloodframeFrameContext();
    public static native boolean extrapolate(int source0, int source1, int output, float scaleFactor);
}
