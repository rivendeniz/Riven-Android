# Riven Launcher - PojavLauncher (GPL-3.0) Native Köprü CMake Yapılandırması
# Desteklenen mimariler: arm64-v8a (birincil), armeabi-v7a, x86_64
# Not: Masaüstü OpenGL uyumluluğu için sıfırdan GL sürücüsü yazılmaz;
# PojavLauncher'ın GL4ES (libgl4es_114.so) / Zink / ANGLE (ES 3.x -> GL) shim'i bağlanır.

cmake_minimum_required(VERSION 3.22.1)
project(riven_pojav_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_STANDARD 11)

# ABI bilgilendirmesi
if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
    add_compile_definitions(RIVEN_PRIMARY_ABI=1 RIVEN_ABI_NAME="arm64-v8a")
elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
    add_compile_definitions(RIVEN_PRIMARY_ABI=0 RIVEN_ABI_NAME="armeabi-v7a")
elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "x86_64")
    add_compile_definitions(RIVEN_PRIMARY_ABI=0 RIVEN_ABI_NAME="x86_64")
else()
    add_compile_definitions(RIVEN_PRIMARY_ABI=0 RIVEN_ABI_NAME="unknown")
endif()

# 1. Pojav GLFW Android Portu (Dokunmatik/Klavye/Cursor/ANativeWindow olay kuyruğu)
add_library(
    pojav_glfw_port
    STATIC
    pojav_glfw_android.cpp
)
target_compile_options(pojav_glfw_port PRIVATE -O2 -Wall -Wextra)

# 2. Pojav LWJGL3 + OpenAL + GLES3->GL (GL4ES) Uyumluluk Shim Bağlayıcısı
add_library(
    pojav_lwjgl3_shim
    STATIC
    pojav_lwjgl3_openal_shim.cpp
)
target_compile_options(pojav_lwjgl3_shim PRIVATE -O2 -Wall -Wextra)

# 3. Ana JNI Köprüsü (libriven_pojav_bridge.so)
add_library(
    riven_pojav_bridge
    SHARED
    pojav_jni_bridge.cpp
)
target_compile_options(riven_pojav_bridge PRIVATE -O2 -Wall -Wextra -fvisibility=hidden)

find_library(log-lib log)
find_library(android-lib android)
find_library(egl-lib EGL)
find_library(gles3-lib GLESv3)
find_library(opensles-lib OpenSLES)

target_link_libraries(
    riven_pojav_bridge
    PRIVATE
    pojav_glfw_port
    pojav_lwjgl3_shim
    ${android-lib}
    ${log-lib}
    ${egl-lib}
    ${gles3-lib}
    ${opensles-lib}
    dl
)
