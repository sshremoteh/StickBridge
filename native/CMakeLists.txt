cmake_minimum_required(VERSION 3.22.1)
project(stickbridge_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_compile_options(-O3)

# Build libwebp (static)
set(WEBP_BUILD_ANIM_UTILS OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_CWEBP OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_DWEBP OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_GIF2WEBP OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_IMG2WEBP OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_VWEBP OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_WEBPINFO OFF CACHE BOOL "" FORCE)
set(WEBP_BUILD_WEBPMUX ON CACHE BOOL "" FORCE)
set(WEBP_BUILD_LIBWEBPMUX ON CACHE BOOL "" FORCE)
set(WEBP_BUILD_EXTRAS OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
add_subdirectory(third_party/libwebp EXCLUDE_FROM_ALL)

# Build rlottie (static)
set(LOTTIE_MODULE OFF CACHE BOOL "" FORCE)
set(LOTTIE_TEST OFF CACHE BOOL "" FORCE)
set(LOTTIE_EXAMPLE OFF CACHE BOOL "" FORCE)
set(LOTTIE_CACHE ON CACHE BOOL "" FORCE)
set(LOTTIE_THREAD OFF CACHE BOOL "" FORCE)
add_subdirectory(third_party/rlottie EXCLUDE_FROM_ALL)

# Prebuilt libvpx static library per ABI
add_library(vpx STATIC IMPORTED)
set_target_properties(vpx PROPERTIES
    IMPORTED_LOCATION "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/${ANDROID_ABI}/libvpx.a"
)

add_library(stickbridge_native SHARED
    src/jni_bridge.cpp
    src/webp_encoder_helper.cpp
    src/static_webp_converter.cpp
    src/tgs_converter.cpp
    src/webm_demuxer.cpp
    src/webm_converter.cpp
)

target_include_directories(stickbridge_native PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/src
    ${CMAKE_CURRENT_SOURCE_DIR}/third_party/libwebp/src
    ${CMAKE_CURRENT_SOURCE_DIR}/third_party/rlottie/inc
    ${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/${ANDROID_ABI}/include
)

target_link_libraries(stickbridge_native
    webp
    webpdemux
    libwebpmux
    rlottie
    vpx
    z
    log
    android
)
