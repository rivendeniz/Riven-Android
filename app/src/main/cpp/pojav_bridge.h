#ifndef RIVEN_POJAV_BRIDGE_H
#define RIVEN_POJAV_BRIDGE_H

#include <android/native_window.h>
#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// PojavLauncher GPL-3.0 native modül dosya adları
#define POJAV_LIB_EXEC "libpojavexec.so"
#define POJAV_LIB_GLFW "libglfw.so"
#define POJAV_LIB_LWJGL_OPENGL "liblwjgl_opengl.so"
#define POJAV_LIB_OPENAL "libopenal.so"
#define POJAV_LIB_GL4ES "libgl4es_114.so"

typedef enum {
    POJAV_EVENT_KEY = 1,
    POJAV_EVENT_CHAR = 2,
    POJAV_EVENT_CURSOR_POS = 3,
    POJAV_EVENT_MOUSE_BUTTON = 4,
    POJAV_EVENT_SCROLL = 5,
    POJAV_EVENT_WINDOW_SIZE = 6
} PojavInputEventType;

typedef struct {
    PojavInputEventType type;
    int32_t code;
    int32_t action;
    int32_t mods;
    double x;
    double y;
} PojavInputEvent;

// Pojav GLFW Android portu fonksiyonları (pojav_glfw_android.cpp)
void pojav_glfw_reset_queue(void);
void pojav_glfw_push_key(int32_t keyCode, int32_t scanCode, bool isDown, int32_t mods);
void pojav_glfw_push_char(uint32_t codePoint);
void pojav_glfw_push_cursor_pos(double x, double y);
void pojav_glfw_push_mouse_button(int32_t button, bool isDown, int32_t mods);
void pojav_glfw_push_scroll(double xOffset, double yOffset);
void pojav_glfw_push_window_size(int32_t width, int32_t height);
int32_t pojav_glfw_poll_events(PojavInputEvent* outBuffer, int32_t maxEvents);
void pojav_glfw_set_cursor_grabbed(bool grabbed);
bool pojav_glfw_is_cursor_grabbed(void);

// Pojav LWJGL3 + OpenAL + GL4ES (GLES 3.x -> Desktop GL) shim yükleyicisi
typedef struct {
    bool glShimLoaded;
    bool openAlLoaded;
    bool lwjglLoaded;
    bool pojavExecLoaded;
    char activeRendererName[64];
} PojavShimStatus;

PojavShimStatus pojav_shim_init(const char* nativeLibDir, const char* rendererLibName);
void pojav_shim_attach_window(ANativeWindow* window, int32_t width, int32_t height);
void pojav_shim_resize_window(int32_t width, int32_t height);
void pojav_shim_detach_window(void);
void pojav_shim_shutdown(void);

#ifdef __cplusplus
}
#endif

#endif // RIVEN_POJAV_BRIDGE_H
