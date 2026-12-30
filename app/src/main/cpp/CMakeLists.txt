cmake_minimum_required(VERSION 3.22.1)
project(afme LANGUAGES CXX)

# Bloodframe is pinned as a git submodule. It builds the MIT-licensed native
# Vulkan frame-generation runtime; the MAKO-FG model is fetched separately
# at runtime and is never bundled in this APK.
set(BLOODFRAME ON CACHE BOOL "Build the Bloodframe Android Vulkan backend" FORCE)
set(BLOODFRAME_BUILD_SMOKE OFF CACHE BOOL "Smoke tests are run on a device harness" FORCE)
add_subdirectory(
    ${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/bloodframe
    ${CMAKE_CURRENT_BINARY_DIR}/bloodframe
)

add_library(afme SHARED AdrenoFrameMotion.cpp)
target_compile_features(afme PRIVATE cxx_std_17)

find_library(ANDROID_LOG_LIB log)
find_library(ANDROID_EGL_LIB EGL)
find_library(ANDROID_GLES_LIB GLESv3)

target_link_libraries(
    afme
    PRIVATE
    bloodframe
    ${ANDROID_LOG_LIB}
    ${ANDROID_EGL_LIB}
    ${ANDROID_GLES_LIB}
)
