package com.riven.amethyst.prefs

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object LauncherPreferences {
    // Preference keys
    const val PREF_KEY_CURRENT_PROFILE = "current_profile"
    const val PREF_KEY_SKIP_NOTIFICATION_CHECK = "skip_notification_check"
    
    // Notch
    const val PREF_IGNORE_NOTCH = "ignore_notch"
    const val PREF_NOTCH_SIZE = "notch_size"
    
    // Performance
    const val PREF_SUSTAINED_PERFORMANCE = "sustained_performance"
    
    // Rendering
    const val PREF_USE_ALTERNATE_SURFACE = "use_alternate_surface"
    const val PREF_FORCE_ENABLE_TOUCHCONTROLLER = "force_enable_touchcontroller"
    const val PREF_GAMEPAD_FORCEDSDL_PASSTHRU = "gamepad_forced_sdl_passthru"
    
    // Controls
    const val PREF_VIRTUAL_MOUSE_START = "virtual_mouse_start"
    const val PREF_ENABLE_GYRO = "enable_gyro"
    const val PREF_KEYBOARD_PANNING = "keyboard_panning"
    const val PREF_DEFAULTCTRL_PATH = "default_ctrl_path"
    
    // Java
    const val PREF_CUSTOM_JAVA_ARGS = "custom_java_args"
    
    // RAM
    const val PREF_RAM_ALLOCATION = "ram_allocation"
    
    // Notch size cache
    private var notchSize = 0

    private lateinit var defaultPrefs: SharedPreferences

    fun init(context: Context) {
        defaultPrefs = PreferenceManager.getDefaultSharedPreferences(context)
    }

    fun loadPreferences(context: Context) {
        init(context)
        computeNotchSize(context)
    }

    fun computeNotchSize(context: Context) {
        if (defaultPrefs.getBoolean(PREF_IGNORE_NOTCH, false)) {
            notchSize = 0
            return
        }
        
        // Calculate notch size for display cutouts
        val resources = context.resources
        val displayCutout = resources.configuration.displayCutout
        if (displayCutout != null) {
            val safeInsets = displayCutout.safeInsets
            notchSize = maxOf(safeInsets.top, safeInsets.bottom, safeInsets.left, safeInsets.right)
        } else {
            notchSize = 0
        }
        defaultPrefs.edit().putInt(PREF_NOTCH_SIZE, notchSize).apply()
    }

    fun getNotchSize(): Int = notchSize

    // Static accessors for preferences
    val PREF_SUSTAINED_PERFORMANCE_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_SUSTAINED_PERFORMANCE, false)
    
    val PREF_USE_ALTERNATE_SURFACE_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_USE_ALTERNATE_SURFACE, false)
    
    val PREF_FORCE_ENABLE_TOUCHCONTROLLER_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_FORCE_ENABLE_TOUCHCONTROLLER, false)
    
    val PREF_GAMEPAD_FORCEDSDL_PASSTHRU_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_GAMEPAD_FORCEDSDL_PASSTHRU, false)
    
    val PREF_VIRTUAL_MOUSE_START_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_VIRTUAL_MOUSE_START, false)
    
    val PREF_ENABLE_GYRO_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_ENABLE_GYRO, false)
    
    val PREF_KEYBOARD_PANNING_MODE: Boolean
        get() = defaultPrefs.getBoolean(PREF_KEYBOARD_PANNING, true)
    
    val PREF_CUSTOM_JAVA_ARGS_VALUE: String
        get() = defaultPrefs.getString(PREF_CUSTOM_JAVA_ARGS, "") ?: ""
    
    val PREF_RAM_ALLOCATION_VALUE: Int
        get() = defaultPrefs.getInt(PREF_RAM_ALLOCATION, 2048)
    
    val PREF_DEFAULTCTRL_PATH_VALUE: String
        get() = defaultPrefs.getString(PREF_DEFAULTCTRL_PATH, "") ?: ""
}

class LauncherPreferenceFragment : androidx.preference.PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: android.os.Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
    }
}

class QuickSettingSideDialog(
    context: Context,
    private val controlLayout: ControlLayout
) : androidx.appcompat.app.AlertDialog(context) {

    init {
        // Setup quick settings dialog
    }

    fun appear(show: Boolean) {
        if (show) show() else dismiss()
    }

    open fun onResolutionChanged() {}
    open fun onGyroStateChanged() {}
}