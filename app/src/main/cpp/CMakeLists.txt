cmake_minimum_required(VERSION 3.22.1)
project(afme LANGUAGES CXX)

add_library(afme SHARED AdrenoFrameMotion.cpp)
target_compile_features(afme PRIVATE cxx_std_17)

find_library(log-lib log)
find_library(egl-lib EGL)
find_library(gles-lib GLESv3)

target_link_libraries(afme PRIVATE ${log-lib} ${egl-lib} ${gles-lib})
