#include "pojav_bridge.h"

#include <android/log.h>
#include <dlfcn.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define LOG_TAG "PojavLwjglShim"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace {
using PojavSetWindowFn = void (*)(ANativeWindow*, int32_t, int32_t);
using PojavVoidFn = void (*)(void);

void* g_glShimHandle = nullptr;
void* g_openAlHandle = nullptr;
void* g_lwjglHandle = nullptr;
void* g_pojavExecHandle = nullptr;

PojavSetWindowFn g_pojavSetWindow = nullptr;
PojavVoidFn g_gl4esInit = nullptr;

void* tryOpenSo(const char* nativeLibDir, const char* soName) {
    if (nativeLibDir && nativeLibDir[0] != '\0') {
        char fullPath[512];
        snprintf(fullPath, sizeof(fullPath), "%s/%s", nativeLibDir, soName);
        void* handle = dlopen(fullPath, RTLD_NOW | RTLD_GLOBAL);
        if (handle) {
            LOGI("Yuklendi: %s", fullPath);
            return handle;
        }
    }
    void* fallback = dlopen(soName, RTLD_NOW | RTLD_GLOBAL);
    if (fallback) {
        LOGI("Yuklendi (sistem yolu): %s", soName);
    } else {
        LOGW("Opsiyonel Pojav modulu henuz jniLibs altinda yok: %s (%s)", soName, dlerror());
    }
    return fallback;
}
} // namespace

extern "C" {

PojavShimStatus pojav_shim_init(const char* nativeLibDir, const char* rendererLibName) {
    PojavShimStatus status{};
    const char* targetGl = (rendererLibName && rendererLibName[0] != '\0')
        ? rendererLibName
        : POJAV_LIB_GL4ES;

    snprintf(status.activeRendererName, sizeof(status.activeRendererName), "%s", targetGl);

    // GL4ES / Zink / ANGLE için OpenGL ES 3.x ortam ayarları (sıfırdan GL köprüsü yazılmaz)
    setenv("LIBGL_ES", "3", 1);
    setenv("LIBGL_MIPMAP", "3", 1);
    setenv("ALSOFT_DRIVERS", "opensl", 1);

    g_glShimHandle = tryOpenSo(nativeLibDir, targetGl);
    if (g_glShimHandle) {
        status.glShimLoaded = true;
        g_gl4esInit = reinterpret_cast<PojavVoidFn>(dlsym(g_glShimHandle, "gl4es_Initialize"));
        if (g_gl4esInit) {
            g_gl4esInit();
            LOGI("GL4ES ES3 -> Desktop GL shim baslatildi.");
        }
    }

    g_openAlHandle = tryOpenSo(nativeLibDir, POJAV_LIB_OPENAL);
    status.openAlLoaded = (g_openAlHandle != nullptr);

    g_lwjglHandle = tryOpenSo(nativeLibDir, POJAV_LIB_LWJGL_OPENGL);
    status.lwjglLoaded = (g_lwjglHandle != nullptr);

    g_pojavExecHandle = tryOpenSo(nativeLibDir, POJAV_LIB_EXEC);
    if (g_pojavExecHandle) {
        status.pojavExecLoaded = true;
        g_pojavSetWindow = reinterpret_cast<PojavSetWindowFn>(
            dlsym(g_pojavExecHandle, "pojavSetNativeWindow")
        );
    }

    return status;
}

void pojav_shim_attach_window(ANativeWindow* window, int32_t width, int32_t height) {
    if (g_pojavSetWindow) {
        g_pojavSetWindow(window, width, height);
    }
}

void pojav_shim_resize_window(int32_t width, int32_t height) {
    pojav_glfw_push_window_size(width, height);
}

void pojav_shim_detach_window(void) {
    if (g_pojavSetWindow) {
        g_pojavSetWindow(nullptr, 0, 0);
    }
}

void pojav_shim_shutdown(void) {
    pojav_shim_detach_window();
    if (g_pojavExecHandle) { dlclose(g_pojavExecHandle); g_pojavExecHandle = nullptr; }
    if (g_lwjglHandle) { dlclose(g_lwjglHandle); g_lwjglHandle = nullptr; }
    if (g_openAlHandle) { dlclose(g_openAlHandle); g_openAlHandle = nullptr; }
    if (g_glShimHandle) { dlclose(g_glShimHandle); g_glShimHandle = nullptr; }
    g_pojavSetWindow = nullptr;
    g_gl4esInit = nullptr;
}

} // extern "C"
