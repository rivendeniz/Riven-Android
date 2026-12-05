package com.riven.amethyst.customcontrols

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ControlLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    var menuListener: ControlButtonMenuListener? = null
    var isModifiable = false
    private val controls = mutableListOf<ControlView>()

    interface ControlButtonMenuListener {
        fun onClickedMenu()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        // Layout children
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child is ControlView) {
                child.layout(
                    child.x.toInt(),
                    child.y.toInt(),
                    (child.x + child.width).toInt(),
                    (child.y + child.height).toInt()
                )
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Draw controls
    }

    fun setMenuListener(listener: ControlButtonMenuListener) {
        menuListener = listener
    }

    fun setModifiable(modifiable: Boolean) {
        isModifiable = modifiable
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child is ControlView) {
                child.isModifiable = modifiable
            }
        }
    }

    fun toggleControlVisible() {
        // Toggle visibility of controls
    }

    fun refreshControlButtonPositions() {
        requestLayout()
    }

    fun hasMenuButton(): Boolean {
        return true
    }

    fun loadLayout(path: String?) {
        // Load control layout from file
    }

    fun loadLayout(controls: CustomControls?) {
        // Load from CustomControls object
    }

    fun addControlButton(data: ControlData) {
        // Add a button control
    }

    fun addDrawer(data: ControlDrawerData) {
        // Add a drawer control
    }

    fun addJoystickButton(data: ControlJoystickData) {
        // Add joystick control
    }

    fun openLoadDialog() {
        // Open load dialog
    }

    fun openSaveDialog(activity: android.app.Activity) {
        // Open save dialog
    }

    fun openSetDefaultDialog() {
        // Open set default dialog
    }

    fun openExitDialog(activity: android.app.Activity) {
        // Open exit dialog
    }

    fun askToExit(activity: android.app.Activity) {
        // Ask to exit editor
    }
}

class ControlView(context: Context) : View(context) {
    var x = 0f
    var y = 0f
    var width = 0f
    var height = 0f
    var isModifiable = false
}