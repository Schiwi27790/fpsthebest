#include <jni.h>
#include <android/bitmap.h>
#include <android/hardware_buffer.h>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <vulkan/vulkan.h>
#include "bb_lsfg.h"

#include <array>
#include <cstring>
#include <cstdio>
#include <vector>
#include <mutex>
#include <poll.h>
#include <cerrno>
#include <unistd.h>
#include <string>

namespace {
using PFNGLQCOMFRAMEEXTRAPOLATION = void (*)(GLuint, GLuint, GLuint, GLfloat);

PFNGLQCOMFRAMEEXTRAPOLATION getFrameExtrapolation() {
    return reinterpret_cast<PFNGLQCOMFRAMEEXTRAPOLATION>(
        eglGetProcAddress("glExtrapolateTex2DQCOM"));
}

std::mutex gBloodframeMutex;
VkInstance gHostInstance = VK_NULL_HANDLE;
bool gBloodframeInitialized = false;

BbLsfgInfo gBloodframeInfo{};
int gBloodframeContext = -1;
AHardwareBuffer* gInputs[2]{};
AHardwareBuffer* gOutput = nullptr;
uint32_t gWidth = 0, gHeight = 0;
uint64_t gFrameNumber = 0;
bool gPrimed = false;

void releaseFrameContext() {
    if (gBloodframeContext >= 0) {
        bb_lsfg_destroy_context(gBloodframeContext);
        gBloodframeContext = -1;
    }
    for (auto*& buffer : gInputs) {
        if (buffer) AHardwareBuffer_release(buffer);
        buffer = nullptr;
    }
    if (gOutput) AHardwareBuffer_release(gOutput);
    gOutput = nullptr;
    gWidth = gHeight = 0;
    gFrameNumber = 0;
    gPrimed = false;
}

bool allocateBuffer(AHardwareBuffer** buffer, uint32_t width, uint32_t height,
                    uint64_t usage, std::string* error) {
    AHardwareBuffer_Desc desc{};
    desc.width = width;
    desc.height = height;
    desc.layers = 1;
    desc.format = AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM;
    desc.usage = usage;
    const int result = AHardwareBuffer_allocate(&desc, buffer);
    if (result != 0 || *buffer == nullptr) {
        *error = "AHardwareBuffer allocation failed: " + std::to_string(result);
        return false;
    }
    return true;
}

bool copyBitmapToBuffer(const AndroidBitmapInfo& info, void* pixels,
                        AHardwareBuffer* buffer, int* fence, std::string* error) {
    AHardwareBuffer_Desc desc{};
    AHardwareBuffer_describe(buffer, &desc);
    if (desc.width != info.width || desc.height != info.height ||
        desc.format != AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM) {
        *error = "Bitmap/AHardwareBuffer dimensions or format mismatch";
        return false;
    }
    void* target = nullptr;
    const int result = AHardwareBuffer_lock(
        buffer, AHARDWAREBUFFER_USAGE_CPU_WRITE_OFTEN, -1, nullptr, &target);
    if (result != 0 || target == nullptr) {
        *error = "AHardwareBuffer CPU write lock failed: " + std::to_string(result);
        return false;
    }
    const auto* src = static_cast<const uint8_t*>(pixels);
    auto* dst = static_cast<uint8_t*>(target);
    const size_t dstStride = static_cast<size_t>(desc.stride) * 4;
    for (uint32_t y = 0; y < info.height; ++y) {
        std::memcpy(dst + y * dstStride, src + y * info.stride,
                    static_cast<size_t>(info.width) * 4);
    }
    const int unlockResult = AHardwareBuffer_unlock(buffer, fence);
    if (unlockResult != 0) {
        *error = "AHardwareBuffer CPU write unlock failed: " + std::to_string(unlockResult);
        return false;
    }
    return true;
}

bool waitCloseFence(int fd) {
    if (fd < 0) return true;
    pollfd pfd{fd, POLLIN, 0};
    int result;
    do { result = poll(&pfd, 1, 5000); } while (result < 0 && errno == EINTR);
    close(fd);
    return result > 0 && (pfd.revents & (POLLIN | POLLERR | POLLHUP));
}

bool createFrameContext(const AndroidBitmapInfo& info, void* firstPixels,
                        std::string* error) {
    releaseFrameContext();
    const uint64_t inputUsage = gBloodframeInfo.input_ahb_usage |
        AHARDWAREBUFFER_USAGE_CPU_WRITE_OFTEN;
    const uint64_t outputUsage = gBloodframeInfo.output_ahb_usage |
        AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN;
    if (!allocateBuffer(&gInputs[0], info.width, info.height, inputUsage, error) ||
        !allocateBuffer(&gInputs[1], info.width, info.height, inputUsage, error) ||
        !allocateBuffer(&gOutput, info.width, info.height, outputUsage, error)) {
        releaseFrameContext();
        return false;
    }
    int fence0 = -1, fence1 = -1;
    if (!copyBitmapToBuffer(info, firstPixels, gInputs[0], &fence0, error) ||
        !copyBitmapToBuffer(info, firstPixels, gInputs[1], &fence1, error)) {
        if (fence0 >= 0) close(fence0);
        if (fence1 >= 0) close(fence1);
        releaseFrameContext();
        return false;
    }
    if (!waitCloseFence(fence0) || !waitCloseFence(fence1)) {
        *error = "Timed out waiting for initial AHardwareBuffer writes";
        releaseFrameContext();
        return false;
    }
    AHardwareBuffer* outputs[] = {gOutput};
    char nativeError[1024]{};
    gBloodframeContext = bb_lsfg_create_context(
        gInputs[0], gInputs[1], outputs, 1, info.width, info.height,
        VK_FORMAT_R8G8B8A8_UNORM, nativeError, sizeof(nativeError));
    if (gBloodframeContext < 0) {
        *error = nativeError[0] ? nativeError : "Bloodframe context creation failed";
        releaseFrameContext();
        return false;
    }
    gWidth = info.width;
    gHeight = info.height;
    return true;
}

bool copyBufferToBitmap(const AndroidBitmapInfo& info, void* pixels,
                        std::string* error) {
    AHardwareBuffer_Desc desc{};
    AHardwareBuffer_describe(gOutput, &desc);
    void* source = nullptr;
    const int result = AHardwareBuffer_lock(
        gOutput, AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN, -1, nullptr, &source);
    if (result != 0 || source == nullptr) {
        *error = "Generated AHardwareBuffer CPU read lock failed: " + std::to_string(result);
        return false;
    }
    const auto* src = static_cast<const uint8_t*>(source);
    auto* dst = static_cast<uint8_t*>(pixels);
    const size_t srcStride = static_cast<size_t>(desc.stride) * 4;
    for (uint32_t y = 0; y < info.height; ++y) {
        std::memcpy(dst + y * info.stride, src + y * srcStride,
                    static_cast<size_t>(info.width) * 4);
    }
    int fence = -1;
    const int unlockResult = AHardwareBuffer_unlock(gOutput, &fence);
    if (fence >= 0) close(fence);
    if (unlockResult != 0) {
        *error = "Generated AHardwareBuffer unlock failed: " + std::to_string(unlockResult);
        return false;
    }
    return true;
}

bool runBloodframeBitmap(JNIEnv* env, jobject input, jobject output, std::string* error) {
    if (!gBloodframeInitialized) {
        *error = "Bloodframe backend is not initialized";
        return false;
    }
    AndroidBitmapInfo inInfo{}, outInfo{};
    if (AndroidBitmap_getInfo(env, input, &inInfo) != ANDROID_BITMAP_RESULT_SUCCESS ||
        AndroidBitmap_getInfo(env, output, &outInfo) != ANDROID_BITMAP_RESULT_SUCCESS ||
        inInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        outInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        inInfo.width != outInfo.width || inInfo.height != outInfo.height ||
        inInfo.width < 2 || inInfo.height < 2 ||
        static_cast<uint64_t>(inInfo.width) * inInfo.height > 8294400ULL) {
        *error = "Bloodframe requires matching RGBA_8888 bitmaps within supported dimensions";
        return false;
    }
    void* inPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, input, &inPixels) != ANDROID_BITMAP_RESULT_SUCCESS ||
        inPixels == nullptr) {
        *error = "Could not lock captured bitmap pixels";
        return false;
    }
    void* outPixels = nullptr;
    const bool outputLocked =
        AndroidBitmap_lockPixels(env, output, &outPixels) == ANDROID_BITMAP_RESULT_SUCCESS &&
        outPixels != nullptr;
    if (!outputLocked) {
        AndroidBitmap_unlockPixels(env, input);
        *error = "Could not lock generated bitmap pixels";
        return false;
    }

    bool generated = false;
    do {
        if (gWidth != inInfo.width || gHeight != inInfo.height || gBloodframeContext < 0) {
            if (!createFrameContext(inInfo, inPixels, error)) break;
        }
        if (!gPrimed) {
            BbLsfgPresent history{};
            char nativeError[1024]{};
            if (bb_lsfg_present(gBloodframeContext, -1, 0, &history,
                                nativeError, sizeof(nativeError)) != 0) {
                *error = nativeError[0] ? nativeError : "Could not prime Bloodframe history";
                break;
            }
            if (bb_lsfg_wait(gBloodframeContext, 5000000000ULL) != 0) {
                *error = "Bloodframe temporal-history priming timed out";
                for (int fd : history.out_ready_fd) if (fd >= 0) close(fd);
                if (history.batch_complete_fd >= 0) close(history.batch_complete_fd);
                break;
            }
            for (int fd : history.out_ready_fd) if (fd >= 0) close(fd);
            if (history.batch_complete_fd >= 0) close(history.batch_complete_fd);
            gPrimed = true;
            gFrameNumber = 1;
            break; // First frame initializes history; it is not counted as generated.
        }

        const uint32_t slot = static_cast<uint32_t>(gFrameNumber % 2);
        int inputFence = -1;
        if (!copyBitmapToBuffer(inInfo, inPixels, gInputs[slot], &inputFence, error)) {
            if (inputFence >= 0) close(inputFence);
            break;
        }
        BbLsfgPresent result{};
        char nativeError[1024]{};
        if (bb_lsfg_present(gBloodframeContext, inputFence, 1, &result,
                            nativeError, sizeof(nativeError)) != 0) {
            *error = nativeError[0] ? nativeError : "Bloodframe frame submission failed";
            break;
        }
        ++gFrameNumber;
        if (bb_lsfg_wait(gBloodframeContext, 5000000000ULL) != 0) {
            *error = "Bloodframe GPU completion timed out";
            for (int fd : result.out_ready_fd) if (fd >= 0) close(fd);
            if (result.batch_complete_fd >= 0) close(result.batch_complete_fd);
            break;
        }
        for (int fd : result.out_ready_fd) if (fd >= 0) close(fd);
        if (result.batch_complete_fd >= 0) close(result.batch_complete_fd);
        generated = copyBufferToBitmap(outInfo, outPixels, error);
    } while (false);

    AndroidBitmap_unlockPixels(env, output);
    AndroidBitmap_unlockPixels(env, input);
    return generated;
}

jstring toJavaString(JNIEnv* env, const std::string& value) {
    return env->NewStringUTF(value.c_str());
}

std::string initializeMakoRuntime(const char* modelPath) {
    if (modelPath == nullptr || modelPath[0] == '\0') {
        return "ERROR|MAKO model directory path is empty";
    }

    std::lock_guard<std::mutex> lock(gBloodframeMutex);
    if (gBloodframeInitialized) {
        char diagnostics[1024]{};
        bb_lsfg_diagnostics(diagnostics, sizeof(diagnostics));
        return std::string("READY|") + diagnostics;
    }

    VkApplicationInfo appInfo{VK_STRUCTURE_TYPE_APPLICATION_INFO};
    appInfo.pApplicationName = "FPS The Best";
    appInfo.applicationVersion = 1;
    appInfo.pEngineName = "FPS The Best Vulkan host";
    appInfo.engineVersion = 1;
    appInfo.apiVersion = VK_API_VERSION_1_1;

    VkInstanceCreateInfo createInfo{VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
    createInfo.pApplicationInfo = &appInfo;

    VkInstance instance = VK_NULL_HANDLE;
    VkResult result = vkCreateInstance(&createInfo, nullptr, &instance);
    if (result != VK_SUCCESS || instance == VK_NULL_HANDLE) {
        return "ERROR|vkCreateInstance failed: " + std::to_string(result);
    }

    auto enumeratePhysicalDevices =
        reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(
            vkGetInstanceProcAddr(instance, "vkEnumeratePhysicalDevices"));
    auto getProperties2 =
        reinterpret_cast<PFN_vkGetPhysicalDeviceProperties2>(
            vkGetInstanceProcAddr(instance, "vkGetPhysicalDeviceProperties2"));

    if (enumeratePhysicalDevices == nullptr || getProperties2 == nullptr) {
        vkDestroyInstance(instance, nullptr);
        return "ERROR|Vulkan 1.1 physical-device identity functions unavailable";
    }

    uint32_t count = 0;
    result = enumeratePhysicalDevices(instance, &count, nullptr);
    if (result != VK_SUCCESS || count == 0) {
        vkDestroyInstance(instance, nullptr);
        return "ERROR|No Vulkan physical device found: " + std::to_string(result);
    }

    std::vector<VkPhysicalDevice> devices(count);
    result = enumeratePhysicalDevices(instance, &count, devices.data());
    if (result != VK_SUCCESS || count == 0) {
        vkDestroyInstance(instance, nullptr);
        return "ERROR|Vulkan physical-device enumeration failed: " + std::to_string(result);
    }

    VkPhysicalDeviceIDProperties selectedIds{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES};
    VkPhysicalDeviceProperties2 selectedProperties{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2};
    bool selectedQualcomm = false;

    for (uint32_t i = 0; i < count; ++i) {
        VkPhysicalDeviceIDProperties ids{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES};
        VkPhysicalDeviceProperties2 properties{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2};
        properties.pNext = &ids;
        getProperties2(devices[i], &properties);
        if (i == 0 || properties.properties.vendorID == 0x5143) {
            selectedIds = ids;
            selectedProperties = properties;
            selectedProperties.pNext = nullptr;
        }
        if (properties.properties.vendorID == 0x5143) {
            selectedQualcomm = true;
            break;
        }
    }

    const auto allZero = [](const uint8_t* bytes, size_t size) {
        for (size_t i = 0; i < size; ++i) if (bytes[i] != 0) return false;
        return true;
    };
    if (allZero(selectedIds.deviceUUID, VK_UUID_SIZE) ||
        allZero(selectedIds.driverUUID, VK_UUID_SIZE)) {
        vkDestroyInstance(instance, nullptr);
        return "ERROR|Vulkan driver did not provide a valid device/driver UUID";
    }

    BbLsfgConfigV2 config{};
    config.struct_size = sizeof(BbLsfgConfigV2);
    config.version = BB_LSFG_CONFIG_VERSION;
    config.backend = BB_LSFG_BACKEND_MAKO_EXPERIMENTAL;
    config.reserved = 0;
    config.config.vk_get_instance_proc_addr =
        reinterpret_cast<void*>(vkGetInstanceProcAddr);
    std::memcpy(config.config.device_uuid, selectedIds.deviceUUID, VK_UUID_SIZE);
    std::memcpy(config.config.driver_uuid, selectedIds.driverUUID, VK_UUID_SIZE);
    config.config.flow_scale = 0.5f;
    config.config.performance = 1;
    config.config.generation_count = 1; // 2x: one generated frame per real frame
    config.config.shared_format = VK_FORMAT_R8G8B8A8_UNORM;
    config.config.hdr = 0;
    config.config.fp16 = 0;
    config.model_path = modelPath;

    BbLsfgInfo info{};
    char error[1024]{};
    const int initResult = bb_lsfg_init_v2(&config, &info, error, sizeof(error));
    if (initResult != 0) {
        vkDestroyInstance(instance, nullptr);
        const std::string reason = error[0] ? error : "unknown Bloodframe initialization error";
        return "ERROR|Bloodframe MAKO initialization failed: " + reason;
    }

    gHostInstance = instance;
    gBloodframeInfo = info;
    gBloodframeInitialized = true;

    char diagnostics[1024]{};
    bb_lsfg_diagnostics(diagnostics, sizeof(diagnostics));
    const auto& props = selectedProperties.properties;
    return std::string("READY|") + diagnostics +
        "|device=" + props.deviceName +
        "|vendor=0x" + [] (uint32_t value) {
            char buffer[16]{};
            std::snprintf(buffer, sizeof(buffer), "%04x", value);
            return std::string(buffer);
        }(props.vendorID) +
        "|qualcomm=" + (selectedQualcomm ? "true" : "false") +
        "|ahb_input_usage=" + std::to_string(info.input_ahb_usage) +
        "|ahb_output_usage=" + std::to_string(info.output_ahb_usage) +
        "|sync_fd=" + (info.sync_fd_ok ? "true" : "false");
}

void shutdownMakoRuntime() {
    std::lock_guard<std::mutex> lock(gBloodframeMutex);
    if (!gBloodframeInitialized) return;
    releaseFrameContext();
    bb_lsfg_shutdown();
    gBloodframeInitialized = false;
    if (gHostInstance != VK_NULL_HANDLE) {
        vkDestroyInstance(gHostInstance, nullptr);
        gHostInstance = VK_NULL_HANDLE;
    }
}
} // namespace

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

extern "C" JNIEXPORT jboolean JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_hasBloodframeApi(JNIEnv*, jclass) {
    // The library is a linked dependency. Verify the full MAKO-capable v2 API,
    // not just a Vulkan version string or the presence of libbloodframe.so.
    // Direct references above in initializeMakoRuntime() make these API exports
    // required link-time dependencies; reaching this JNI method proves linkage.
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_initializeBloodframe(
    JNIEnv* env, jclass, jstring modelPath) {
    if (modelPath == nullptr) return toJavaString(env, "ERROR|Model path is null");
    const char* path = env->GetStringUTFChars(modelPath, nullptr);
    if (path == nullptr) return toJavaString(env, "ERROR|Could not read model path");
    const std::string result = initializeMakoRuntime(path);
    env->ReleaseStringUTFChars(modelPath, path);
    return toJavaString(env, result);
}

extern "C" JNIEXPORT void JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_shutdownBloodframe(JNIEnv*, jclass) {
    shutdownMakoRuntime();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_isBloodframeInitialized(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(gBloodframeMutex);
    return gBloodframeInitialized ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_generateBloodframeFrame(
    JNIEnv* env, jclass, jobject input, jobject output) {
    std::lock_guard<std::mutex> lock(gBloodframeMutex);
    std::string error;
    const bool generated = runBloodframeBitmap(env, input, output, &error);
    if (!generated && !error.empty()) {
        __android_log_print(ANDROID_LOG_WARN, "FPSTheBest", "Bloodframe: %s", error.c_str());
    }
    return generated ? 1 : (error.empty() ? 0 : -1);
}

extern "C" JNIEXPORT void JNICALL
Java_com_fpsthebest_app_capture_AdrenoFrameMotion_resetBloodframeFrameContext(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(gBloodframeMutex);
    if (gBloodframeInitialized) releaseFrameContext();
}
