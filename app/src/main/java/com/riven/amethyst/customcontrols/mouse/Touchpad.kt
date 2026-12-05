package com.riven.amethyst.customcontrols.mouse

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class Touchpad @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var isMouseMode = false
    private var lastX = 0f
    private var lastY = 0f
    private val listeners = mutableListOf<GrabListener>()

    interface GrabListener {
        fun onGrabChanged(grabbed: Boolean)
    }

    fun addGrabListener(listener: GrabListener) {
        listeners.add(listener)
    }

    fun removeGrabListener(listener: GrabListener) {
        listeners.remove(listener)
    }

    fun switchState(): Boolean {
        isMouseMode = !isMouseMode
        for (listener in listeners) {
            listener.onGrabChanged(isMouseMode)
        }
        return isMouseMode
    }

    fun isGrabbing(): Boolean = isMouseMode

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isMouseMode) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                // Send mouse down
                nativeMouseButton(1, true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                // Send mouse move
                nativeMouseMove(dx, dy)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                nativeMouseButton(1, false)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        // Draw touchpad indicator if in mouse mode
        if (isMouseMode) {
            // Draw subtle indicator
        }
        super.onDraw(canvas)
    }

    external fun nativeMouseButton(button: Int, down: Boolean)
    external fun nativeMouseMove(dx: Float, dy: Float)
}

class GyroControl(private val context: Context) {
    private var sensorManager: android.hardware.SensorManager? = null
    private var sensor: android.hardware.Sensor? = null
    private var listener: android.hardware.SensorEventListener? = null

    fun enable() {
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
        sensor = sensorManager?.getDefaultSensor(android.hardware.Sensor.TYPE_GYROSCOPE)
        if (sensor != null) {
            listener = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                    if (event?.values != null) {
                        nativeGyro(event.values[0], event.values[1], event.values[2])
                    }
                }
                override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
            }
            sensorManager?.registerListener(listener!!, sensor!!, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun disable() {
        sensorManager?.unregisterListener(listener)
        listener = null
    }

    fun updateOrientation() {
        // Update orientation for gyro
    }

    external fun nativeGyro(x: Float, y: Float, z: Float)
}

class HotbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : android.widget.LinearLayout(context, attrs, defStyleAttr) {

    private var lastIndex = 0

    init {
        orientation = HORIZONTAL
        gravity = android.view.Gravity.CENTER_HORIZONTAL
    }

    fun setmLastIndex(index: Int) {
        lastIndex = index
        // Update hotbar selection
    }

    fun onResolutionChanged() {
        // Handle resolution change
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Draw hotbar slots
    }
}