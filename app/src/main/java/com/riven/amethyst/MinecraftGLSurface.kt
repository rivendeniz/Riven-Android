package com.riven.amethyst

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.SurfaceHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MinecraftGLSurface @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : GLSurfaceView(context, attrs, defStyleAttr) {

    private var surfaceReadyListener: (() -> Unit)? = null
    private var gameService: GameService? = null
    private var touchpad: Touchpad? = null

    init {
        setEGLContextClientVersion(3)
        setPreserveEGLContextOnPause(true)
        setRenderMode(RENDERMODE_WHEN_DIRTY)
        setRenderer(MinecraftRenderer())
    }

    fun setSurfaceReadyListener(listener: () -> Unit) {
        surfaceReadyListener = listener
    }

    fun start(gameService: GameService, touchpad: Touchpad) {
        this.gameService = gameService
        this.touchpad = touchpad
        requestRender()
    }

    fun refreshSize() {
        requestLayout()
        requestRender()
    }

    inner class MinecraftRenderer : GLSurfaceView.Renderer {
        override fun onSurfaceCreated(gl: android.opengl.GL10, config: android.opengl.EGLConfig) {
            // Initialize native rendering
            nativeSurfaceCreated()
            surfaceReadyListener?.invoke()
        }

        override fun onSurfaceChanged(gl: android.opengl.GL10, width: Int, height: Int) {
            nativeSurfaceChanged(width, height)
        }

        override fun onDrawFrame(gl: android.opengl.GL10) {
            nativeDrawFrame()
        }
    }

    // Native methods (implemented in JNI)
    external fun nativeSurfaceCreated()
    external fun nativeSurfaceChanged(width: Int, height: Int)
    external fun nativeDrawFrame()
}