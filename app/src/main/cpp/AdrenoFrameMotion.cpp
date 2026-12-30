#include <jni.h>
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

    VkPhysicalDevice selected = devices[0];
    VkPhysicalDeviceIDProperties selectedIds{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES};
    VkPhysicalDeviceProperties2 selectedProperties{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2};
    bool selectedQualcomm = false;

    for (uint32_t i = 0; i < count; ++i) {
        VkPhysicalDeviceIDProperties ids{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES};
        VkPhysicalDeviceProperties2 properties{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2};
        properties.pNext = &ids;
        getProperties2(devices[i], &properties);
        if (i == 0 || properties.properties.vendorID == 0x5143) {
            selected = devices[i];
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
    return bb_lsfg_init_v2 != nullptr &&
           bb_lsfg_create_context != nullptr &&
           bb_lsfg_present != nullptr &&
           bb_lsfg_wait != nullptr &&
           bb_lsfg_destroy_context != nullptr &&
           bb_lsfg_shutdown != nullptr
        ? JNI_TRUE : JNI_FALSE;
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
