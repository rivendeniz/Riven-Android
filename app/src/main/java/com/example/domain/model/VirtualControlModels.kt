package com.example.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * PojavLauncher Android GLFW portu ile eşleşen GLFW tuş ve fare kodları.
 */
object PojavGlfwKeyCodes {
    const val KEY_W = 87
    const val KEY_A = 65
    const val KEY_S = 83
    const val KEY_D = 68
    const val KEY_E = 69
    const val KEY_T = 84
    const val KEY_Q = 81
    const val KEY_SPACE = 32
    const val KEY_LEFT_SHIFT = 340
    const val KEY_LEFT_CONTROL = 341
    const val KEY_ESCAPE = 256
    const val KEY_F3 = 292
    const val KEY_F5 = 294
    const val KEY_1 = 49

    const val MOUSE_BUTTON_LEFT = 0
    const val MOUSE_BUTTON_RIGHT = 1
    const val MOUSE_BUTTON_MIDDLE = 2
}

@Serializable
enum class VirtualControlKind {
    KEY,
    MOUSE_BUTTON,
    TOGGLE_CURSOR_GRAB
}

/**
 * Özelleştirilebilir sanal dokunmatik buton tanımı (konum, boyut, şeffaflık, GLFW kodu).
 */
@Serializable
data class VirtualControlButtonConfig(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val sizeDp: Float = 56f,
    val opacity: Float = 0.72f,
    val kind: VirtualControlKind = VirtualControlKind.KEY,
    val code: Int = 0
)

@Serializable
data class VirtualControlLayoutConfig(
    val buttons: List<VirtualControlButtonConfig> = defaultButtons(),
    val touchLookSensitivity: Float = 1.15f
) {
    fun toJsonString(): String = jsonCodec.encodeToString(serializer(), this)

    companion object {
        private val jsonCodec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJsonOrDefault(raw: String): VirtualControlLayoutConfig {
            if (raw.isBlank()) return VirtualControlLayoutConfig()
            return runCatching {
                jsonCodec.decodeFromString(serializer(), raw)
            }.getOrDefault(VirtualControlLayoutConfig())
        }

        fun defaultButtons(): List<VirtualControlButtonConfig> = listOf(
            // Sol alt: WASD kümesi
            VirtualControlButtonConfig("key_w", "W", 0.12f, 0.58f, 54f, 0.75f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_W),
            VirtualControlButtonConfig("key_a", "A", 0.05f, 0.71f, 54f, 0.75f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_A),
            VirtualControlButtonConfig("key_s", "S", 0.12f, 0.84f, 54f, 0.75f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_S),
            VirtualControlButtonConfig("key_d", "D", 0.19f, 0.71f, 54f, 0.75f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_D),
            VirtualControlButtonConfig("key_sneak", "EĞİL", 0.05f, 0.48f, 52f, 0.68f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_LEFT_SHIFT),

            // Sağ alt: Saldır, Kullan, Zıpla, Envanter
            VirtualControlButtonConfig("mouse_attack", "SALDIR", 0.76f, 0.62f, 64f, 0.78f, VirtualControlKind.MOUSE_BUTTON, PojavGlfwKeyCodes.MOUSE_BUTTON_LEFT),
            VirtualControlButtonConfig("mouse_use", "KULLAN", 0.88f, 0.56f, 60f, 0.78f, VirtualControlKind.MOUSE_BUTTON, PojavGlfwKeyCodes.MOUSE_BUTTON_RIGHT),
            VirtualControlButtonConfig("key_jump", "ZIPLA", 0.86f, 0.78f, 66f, 0.80f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_SPACE),
            VirtualControlButtonConfig("key_inv", "ENV", 0.73f, 0.82f, 52f, 0.72f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_E),

            // Üst hızlı erişim butonları
            VirtualControlButtonConfig("key_esc", "ESC", 0.04f, 0.16f, 48f, 0.70f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_ESCAPE),
            VirtualControlButtonConfig("key_chat", "SOHBET", 0.14f, 0.16f, 52f, 0.70f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_T),
            VirtualControlButtonConfig("key_f3", "F3", 0.25f, 0.16f, 46f, 0.68f, VirtualControlKind.KEY, PojavGlfwKeyCodes.KEY_F3),
            VirtualControlButtonConfig("toggle_mouse", "FARE", 0.88f, 0.16f, 52f, 0.76f, VirtualControlKind.TOGGLE_CURSOR_GRAB, 0)
        )
    }
}
