cmake_minimum_required(VERSION 3.22.1)
project(afme LANGUAGES CXX)

# Build the pinned, MIT-licensed Bloodframe Android Vulkan runtime.
# The MAKO-FG model remains external and is never bundled into this APK.
set(BLOODFRAME ON CACHE BOOL "Build the Bloodframe Android Vulkan backend" FORCE)
set(BLOODFRAME_BUILD_SMOKE OFF CACHE BOOL "Device smoke tests are built separately" FORCE)
add_subdirectory(
    ${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/bloodframe
    ${CMAKE_CURRENT_BINARY_DIR}/bloodframe
)

add_library(afme SHARED AdrenoFrameMotion.cpp)
target_compile_features(afme PRIVATE cxx_std_17)
target_include_directories(afme PRIVATE
    ${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/bloodframe/android
)

find_library(ANDROID_LOG_LIB log)
find_library(ANDROID_LIB android)
find_library(ANDROID_JNIGRAPHICS_LIB jnigraphics)
find_library(ANDROID_EGL_LIB EGL)
find_library(ANDROID_GLES_LIB GLESv3)
find_library(ANDROID_DL_LIB dl)
find_library(ANDROID_VULKAN_LIB vulkan)

target_link_libraries(
    afme
    PRIVATE
    bloodframe
    ${ANDROID_LOG_LIB}
    ${ANDROID_LIB}
    ${ANDROID_JNIGRAPHICS_LIB}
    ${ANDROID_EGL_LIB}
    ${ANDROID_GLES_LIB}
    ${ANDROID_DL_LIB}
    ${ANDROID_VULKAN_LIB}
)
