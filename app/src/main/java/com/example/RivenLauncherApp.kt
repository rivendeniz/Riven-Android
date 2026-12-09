package com.example

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Riven Launcher uygulama giriş noktası.
 * Hilt bağımlılık grafiğini başlatır.
 */
@HiltAndroidApp
class RivenLauncherApp : Application()
