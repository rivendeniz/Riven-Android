package com.riven.amethyst

import android.app.Application
import kotlinx.coroutines.Executors
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class PojavApplication : Application() {
    companion object {
        val sExecutorService: ExecutorService = Executors.newFixedThreadPool(4)
        
        @Suppress("UNUSED_PARAMETER")
        fun init(context: Application) {
            // Initialize static state
        }
    }
}