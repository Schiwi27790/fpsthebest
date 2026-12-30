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

    /** True when the Bloodframe MAKO runtime is initialized and ready for frame submission. */
    public static native boolean isBloodframeInitialized();

    /** Returns 1 when an interpolated frame is ready, 0 while priming history, or -1 on error. */
    public static native int generateBloodframeFrame(android.graphics.Bitmap input, android.graphics.Bitmap output);
    public static native boolean extrapolate(int source0, int source1, int output, float scaleFactor);
}
