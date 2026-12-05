package com.riven.amethyst

import android.util.Log

object Logger {
    private const val TAG = "RivenAmethyst"
    private var logListener: eventLogListener? = null
    private var logFile: java.io.File? = null
    private var logWriter: java.io.PrintWriter? = null

    typealias eventLogListener = (String) -> Unit

    fun begin(logPath: String) {
        logFile = java.io.File(logPath)
        logFile?.parentFile?.mkdirs()
        try {
            logWriter = java.io.PrintWriter(java.io.FileWriter(logFile!!, true))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open log file", e)
        }
    }

    fun appendToLog(message: String) {
        Log.d(TAG, message)
        logWriter?.println(message)
        logWriter?.flush()
        logListener?.invoke(message)
    }

    fun addLogListener(listener: eventLogListener) {
        logListener = listener
    }

    fun removeLogListener(listener: eventLogListener) {
        if (logListener == listener) {
            logListener = null
        }
    }

    fun printToString(throwable: Throwable): String {
        val sw = java.io.StringWriter()
        val pw = java.io.PrintWriter(sw)
        throwable.printStackTrace(pw)
        return sw.toString()
    }
}