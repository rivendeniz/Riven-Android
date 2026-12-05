package com.riven.amethyst.utils

import android.content.Context
import android.util.Log
import com.riven.amethyst.customcontrols.TouchControllerInputView
import java.io.File

object TouchControllerUtils {
    private const val TAG = "TouchControllerUtils"
    private const val TOUCHCONTROLLER_MOD_ID = "touchcontroller"

    fun hasTouchController(gameDir: File): Boolean {
        val modsDir = File(gameDir, "mods")
        if (!modsDir.exists()) return false
        
        val mods = modsDir.listFiles { _, name -> name.endsWith(".jar") }
        if (mods == null) return false
        
        for (mod in mods) {
            val name = mod.name.lowercase()
            if (name.contains(TOUCHCONTROLLER_MOD_ID)) {
                return true
            }
        }
        return false
    }

    fun initialize(context: Context, inputView: TouchControllerInputView) {
        // Initialize touch controller support
        Log.i(TAG, "TouchController mod detected, enabling touch controller support")
        // The TouchControllerInputView will handle the touch input
    }
}