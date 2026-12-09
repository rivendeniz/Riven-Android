#include "pojav_bridge.h"

#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <mutex>
#include <stdio.h>
#include <string>

#define LOG_TAG "RivenPojavBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_surfaceMutex;
ANativeWindow* g_nativeWindow = nullptr;
EGLDisplay g_eglDisplay = EGL_NO_DISPLAY;
EGLSurface g_eglSurface = EGL_NO_SURFACE;
EGLContext g_eglContext = EGL_NO_CONTEXT;
int32_t g_surfaceWidth = 0;
int32_t g_surfaceHeight = 0;
PojavShimStatus g_shimStatus{};
float g_pulsePhase = 0.0f;

void destroyEglSurfaceLocked() {
    if (g_eglDisplay != EGL_NO_DISPLAY) {
        eglMakeCurrent(g_eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (g_eglSurface != EGL_NO_SURFACE) {
            eglDestroySurface(g_eglDisplay, g_eglSurface);
            g_eglSurface = EGL_NO_SURFACE;
        }
        if (g_eglContext != EGL_NO_CONTEXT) {
            eglDestroyContext(g_eglDisplay, g_eglContext);
            g_eglContext = EGL_NO_CONTEXT;
        }
        eglTerminate(g_eglDisplay);
        g_eglDisplay = EGL_NO_DISPLAY;
    }
}

void releaseNativeWindowLocked() {
    pojav_shim_detach_window();
    destroyEglSurfaceLocked();
    if (g_nativeWindow != nullptr) {
        ANativeWindow_release(g_nativeWindow);
        g_nativeWindow = nullptr;
    }
}

bool initEglEs3Locked(ANativeWindow* window) {
    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY || !eglInitialize(display, nullptr, nullptr)) {
        return false;
    }

    const EGLint configAttribs[] = {
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 24,
        EGL_NONE
    };

    EGLConfig config = nullptr;
    EGLint numConfigs = 0;
    if (!eglChooseConfig(display, configAttribs, &config, 1, &numConfigs) || numConfigs == 0) {
        eglTerminate(display);
        return false;
    }

    const EGLint contextAttribs[] = {
        EGL_CONTEXT_CLIENT_VERSION, 3,
        EGL_NONE
    };
    EGLContext context = eglCreateContext(display, config, EGL_NO_CONTEXT, contextAttribs);
    EGLSurface surface = eglCreateWindowSurface(display, config, window, nullptr);
    if (context == EGL_NO_CONTEXT || surface == EGL_NO_SURFACE) {
        if (surface != EGL_NO_SURFACE) eglDestroySurface(display, surface);
        if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
        eglTerminate(display);
        return false;
    }

    if (!eglMakeCurrent(display, surface, surface, context)) {
        eglDestroySurface(display, surface);
        eglDestroyContext(display, context);
        eglTerminate(display);
        return false;
    }

    g_eglDisplay = display;
    g_eglSurface = surface;
    g_eglContext = context;
    return true;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* /* vm */, void* /* reserved */) {
    LOGI("Riven Pojav JNI Bridge yuklendi (ABI: %s)", RIVEN_ABI_NAME);
    return JNI_VERSION_1_6;
}

JNIEXPORT jstring JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeInitRuntime(
    JNIEnv* env,
    jobject /* thiz */,
    jstring jNativeLibDir,
    jstring jRendererLibName
) {
    const char* nativeDir = jNativeLibDir ? env->GetStringUTFChars(jNativeLibDir, nullptr) : "";
    const char* rendererLib = jRendererLibName ? env->GetStringUTFChars(jRendererLibName, nullptr) : POJAV_LIB_GL4ES;

    {
        std::lock_guard<std::mutex> lock(g_surfaceMutex);
        pojav_glfw_reset_queue();
        g_shimStatus = pojav_shim_init(nativeDir, rendererLib);
    }

    if (jNativeLibDir) env->ReleaseStringUTFChars(jNativeLibDir, nativeDir);
    if (jRendererLibName) env->ReleaseStringUTFChars(jRendererLibName, rendererLib);

    char summary[256];
    snprintf(
        summary,
        sizeof(summary),
        "abi=%s;renderer=%s;glShim=%d;openal=%d;lwjgl=%d;pojavExec=%d",
        RIVEN_ABI_NAME,
        g_shimStatus.activeRendererName,
        g_shimStatus.glShimLoaded ? 1 : 0,
        g_shimStatus.openAlLoaded ? 1 : 0,
        g_shimStatus.lwjglLoaded ? 1 : 0,
        g_shimStatus.pojavExecLoaded ? 1 : 0
    );
    return env->NewStringUTF(summary);
}

JNIEXPORT jboolean JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeAttachSurface(
    JNIEnv* env,
    jobject /* thiz */,
    jobject jSurface,
    jint width,
    jint height
) {
    if (!jSurface) return JNI_FALSE;
    ANativeWindow* window = ANativeWindow_fromSurface(env, jSurface);
    if (!window) {
        LOGE("ANativeWindow_fromSurface basarisiz");
        return JNI_FALSE;
    }

    std::lock_guard<std::mutex> lock(g_surfaceMutex);
    releaseNativeWindowLocked();
    g_nativeWindow = window;
    g_surfaceWidth = width;
    g_surfaceHeight = height;

    // Öncelikle Pojav'ın libpojavexec penceresini bağla; mevcut değilse EGL ES 3.x yüzeyini doğrula
    pojav_shim_attach_window(window, width, height);
    bool eglReady = true;
    if (!g_shimStatus.pojavExecLoaded) {
        eglReady = initEglEs3Locked(window);
    }
    pojav_glfw_push_window_size(width, height);
    LOGI("Surface baglandi (%dx%d), eglReady=%d", width, height, eglReady ? 1 : 0);
    return eglReady ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeResizeSurface(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint width,
    jint height
) {
    std::lock_guard<std::mutex> lock(g_surfaceMutex);
    g_surfaceWidth = width;
    g_surfaceHeight = height;
    if (g_eglDisplay != EGL_NO_DISPLAY && g_eglSurface != EGL_NO_SURFACE) {
        glViewport(0, 0, width, height);
    }
    pojav_shim_resize_window(width, height);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeDetachSurface(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    std::lock_guard<std::mutex> lock(g_surfaceMutex);
    releaseNativeWindowLocked();
    LOGI("Surface ayrildi");
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeStepRenderLoop(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    // Bekleyen GLFW olaylarını tüket (gerçek Pojav oturumunda libpojavexec callback'lerine gider)
    PojavInputEvent events[32];
    (void)pojav_glfw_poll_events(events, 32);

    std::lock_guard<std::mutex> lock(g_surfaceMutex);
    if (!g_shimStatus.pojavExecLoaded &&
        g_eglDisplay != EGL_NO_DISPLAY &&
        g_eglSurface != EGL_NO_SURFACE) {
        // Pojav .so kütüphaneleri henüz yerleştirilmediğinde EGL ES 3.x yüzeyinin canlı olduğunu doğrulayan arka plan taraması
        g_pulsePhase += 0.02f;
        if (g_pulsePhase > 1.0f) g_pulsePhase = 0.0f;
        glViewport(0, 0, g_surfaceWidth, g_surfaceHeight);
        glClearColor(0.039f, 0.047f + (g_pulsePhase * 0.03f), 0.078f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        eglSwapBuffers(g_eglDisplay, g_eglSurface);
    }
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSendKeyEvent(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint keyCode,
    jint scanCode,
    jboolean isDown,
    jint modifiers
) {
    pojav_glfw_push_key(keyCode, scanCode, isDown == JNI_TRUE, modifiers);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSendCharEvent(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint codePoint
) {
    pojav_glfw_push_char(static_cast<uint32_t>(codePoint));
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSendCursorPos(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jdouble x,
    jdouble y
) {
    pojav_glfw_push_cursor_pos(x, y);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSendMouseButton(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint button,
    jboolean isDown,
    jint modifiers
) {
    pojav_glfw_push_mouse_button(button, isDown == JNI_TRUE, modifiers);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSendScroll(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jdouble xOffset,
    jdouble yOffset
) {
    pojav_glfw_push_scroll(xOffset, yOffset);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeSetCursorGrabbed(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jboolean grabbed
) {
    pojav_glfw_set_cursor_grabbed(grabbed == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_example_data_nativebridge_PojavNativeBridge_nativeShutdown(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    std::lock_guard<std::mutex> lock(g_surfaceMutex);
    releaseNativeWindowLocked();
    pojav_shim_shutdown();
    pojav_glfw_reset_queue();
}

} // extern "C"
