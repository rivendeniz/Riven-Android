#include "pojav_bridge.h"

#include <android/log.h>
#include <atomic>
#include <deque>
#include <mutex>

#define LOG_TAG "PojavGlfwPort"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
constexpr size_t kMaxEventQueueSize = 512;
std::mutex g_queueMutex;
std::deque<PojavInputEvent> g_eventQueue;
std::atomic<bool> g_cursorGrabbed{true};

void enqueueEvent(const PojavInputEvent& ev) {
    std::lock_guard<std::mutex> lock(g_queueMutex);
    if (g_eventQueue.size() >= kMaxEventQueueSize) {
        g_eventQueue.pop_front();
    }
    g_eventQueue.push_back(ev);
}
} // namespace

extern "C" {

void pojav_glfw_reset_queue(void) {
    std::lock_guard<std::mutex> lock(g_queueMutex);
    g_eventQueue.clear();
}

void pojav_glfw_push_key(int32_t keyCode, int32_t scanCode, bool isDown, int32_t mods) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_KEY;
    ev.code = keyCode;
    ev.action = isDown ? 1 : 0; // GLFW_PRESS = 1, GLFW_RELEASE = 0
    ev.mods = mods;
    ev.x = static_cast<double>(scanCode);
    enqueueEvent(ev);
}

void pojav_glfw_push_char(uint32_t codePoint) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_CHAR;
    ev.code = static_cast<int32_t>(codePoint);
    enqueueEvent(ev);
}

void pojav_glfw_push_cursor_pos(double x, double y) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_CURSOR_POS;
    ev.x = x;
    ev.y = y;
    enqueueEvent(ev);
}

void pojav_glfw_push_mouse_button(int32_t button, bool isDown, int32_t mods) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_MOUSE_BUTTON;
    ev.code = button;
    ev.action = isDown ? 1 : 0;
    ev.mods = mods;
    enqueueEvent(ev);
}

void pojav_glfw_push_scroll(double xOffset, double yOffset) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_SCROLL;
    ev.x = xOffset;
    ev.y = yOffset;
    enqueueEvent(ev);
}

void pojav_glfw_push_window_size(int32_t width, int32_t height) {
    PojavInputEvent ev{};
    ev.type = POJAV_EVENT_WINDOW_SIZE;
    ev.code = width;
    ev.action = height;
    enqueueEvent(ev);
}

int32_t pojav_glfw_poll_events(PojavInputEvent* outBuffer, int32_t maxEvents) {
    if (!outBuffer || maxEvents <= 0) return 0;
    std::lock_guard<std::mutex> lock(g_queueMutex);
    int32_t count = 0;
    while (!g_eventQueue.empty() && count < maxEvents) {
        outBuffer[count++] = g_eventQueue.front();
        g_eventQueue.pop_front();
    }
    return count;
}

void pojav_glfw_set_cursor_grabbed(bool grabbed) {
    g_cursorGrabbed.store(grabbed, std::memory_order_relaxed);
    LOGI("GLFW cursor grab mode updated: %s", grabbed ? "LOCKED" : "FREE");
}

bool pojav_glfw_is_cursor_grabbed(void) {
    return g_cursorGrabbed.load(std::memory_order_relaxed);
}

} // extern "C"
