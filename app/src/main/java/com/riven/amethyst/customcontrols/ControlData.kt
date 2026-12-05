package com.riven.amethyst.customcontrols

import kotlinx.serialization.Serializable

@Serializable
data class ControlData(
    val name: String = "New",
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 80f,
    val height: Float = 80f,
    val action: String = "",
    val icon: String = "",
    val color: Int = 0xFF22D3EE
) {
    constructor(name: String) : this(name = name)
}

@Serializable
data class ControlDrawerData(
    val name: String = "Drawer",
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 200f,
    val height: Float = 300f,
    val controls: List<ControlData> = emptyList()
)

@Serializable
data class ControlJoystickData(
    val name: String = "Joystick",
    val x: Float = 0f,
    val y: Float = 0f,
    val radius: Float = 80f,
    val deadzone: Float = 0.15f
)

@Serializable
data class CustomControls(
    val version: Int = 1,
    val controls: List<ControlData> = emptyList(),
    val drawers: List<ControlDrawerData> = emptyList(),
    val joysticks: List<ControlJoystickData> = emptyList()
) {
    companion object {
        fun empty(): CustomControls = CustomControls()
    }
}

interface ControlButtonMenuListener {
    fun onClickedMenu()
}

interface EditorExitable {
    fun exitEditor()
}