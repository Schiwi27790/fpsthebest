cmake_minimum_required(VERSION 3.22.1)
project(afme LANGUAGES CXX)

add_library(afme SHARED AdrenoFrameMotion.cpp)
target_compile_features(afme PRIVATE cxx_std_17)

find_library(ANDROID_LOG_LIB log)
find_library(ANDROID_EGL_LIB EGL)
find_library(ANDROID_GLES_LIB GLESv3)

target_link_libraries(afme PRIVATE ${ANDROID_LOG_LIB} ${ANDROID_EGL_LIB} ${ANDROID_GLES_LIB})
