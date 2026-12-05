package com.riven.amethyst.utils

import android.content.Context
import java.io.File
import java.util.Properties

object MCOptionUtils {
    private var optionsFile: File? = null
    private val options = Properties()
    private val listeners = mutableListOf<MCOptionListener>()

    interface MCOptionListener {
        fun onOptionChanged(key: String, value: String?)
    }

    fun load(gameDir: String) {
        optionsFile = File(gameDir, "options.txt")
        options.clear()
        if (optionsFile!!.exists()) {
            optionsFile!!.inputStream().use { input ->
                options.load(input)
            }
        }
        notifyListeners()
    }

    fun save() {
        optionsFile?.outputStream().use { output ->
            options.store(output, "Minecraft Options")
        }
    }

    fun get(key: String): String? {
        return options.getProperty(key)
    }

    fun set(key: String, value: String) {
        options.setProperty(key, value)
        notifyKey(key)
    }

    fun getInt(key: String, default: Int = 0): Int {
        return options.getProperty(key)?.toIntOrNull() ?: default
    }

    fun setInt(key: String, value: Int) {
        set(key, value.toString())
    }

    fun getBoolean(key: String, default: Boolean = false): Boolean {
        return options.getProperty(key)?.toBoolean() ?: default
    }

    fun setBoolean(key: String, value: Boolean) {
        set(key, value.toString())
    }

    fun getFloat(key: String, default: Float = 0f): Float {
        return options.getProperty(key)?.toFloatOrNull() ?: default
    }

    fun setFloat(key: String, value: Float) {
        set(key, value.toString())
    }

    fun getMcScale(): Float {
        return getFloat("guiScale", 0f)
    }

    fun addMCOptionListener(listener: MCOptionListener) {
        listeners.add(listener)
    }

    fun removeMCOptionListener(listener: MCOptionListener) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            for (key in options.keys()) {
                listener.onOptionChanged(key as String, options.getProperty(key as String))
            }
        }
    }

    private fun notifyKey(key: String) {
        for (listener in listeners) {
            listener.onOptionChanged(key, options.getProperty(key))
        }
    }
}