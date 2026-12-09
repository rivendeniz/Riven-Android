package com.example.ui.screens.game

import android.view.Surface
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.data.minecraft.LaunchLogLine
import com.example.data.minecraft.LaunchProcessState
import com.example.data.minecraft.MinecraftLauncher
import com.example.data.nativebridge.PojavNativeBridge
import com.example.data.nativebridge.PojavNativeModuleStatus
import com.example.data.nativebridge.PojavRendererBackend
import com.example.domain.model.Account
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.VirtualControlButtonConfig
import com.example.domain.model.VirtualControlKind
import com.example.domain.model.VirtualControlLayoutConfig
import com.example.domain.repository.AccountRepository
import com.example.ui.navigation.GameSurfaceRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GameSurfaceUiState(
    val versionId: String = "",
    val activeAccount: Account? = null,
    val rendererBackend: PojavRendererBackend = PojavRendererBackend.GL4ES,
    val nativeStatus: PojavNativeModuleStatus = PojavNativeModuleStatus(),
    val launchState: LaunchProcessState = LaunchProcessState.Idle,
    val logs: List<LaunchLogLine> = emptyList(),
    val layoutConfig: VirtualControlLayoutConfig = VirtualControlLayoutConfig(),
    val isCustomizeMode: Boolean = false,
    val selectedButtonId: String? = null,
    val isCursorGrabbed: Boolean = true,
    val isSurfaceReady: Boolean = false,
    val surfaceWidth: Int = 0,
    val surfaceHeight: Int = 0,
    val fpsOverlayEnabled: Boolean = true,
    val currentFps: Int = 0,
    val frameTimeMs: Float = 0f,
    val allocatedRamMb: Int = 2048,
    val activePerformanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val statusBanner: String? = null
)

@HiltViewModel
class GameSurfaceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val pojavNativeBridge: PojavNativeBridge,
    private val minecraftLauncher: MinecraftLauncher,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val route = savedStateHandle.toRoute<GameSurfaceRoute>()
    private val versionId: String = route.versionId

    private val localLayoutOverride = MutableStateFlow<VirtualControlLayoutConfig?>(null)
    private val isCustomizeMode = MutableStateFlow(false)
    private val selectedButtonId = MutableStateFlow<String?>(null)
    private val isCursorGrabbed = MutableStateFlow(true)
    private val surfaceSize = MutableStateFlow(0 to 0)
    private val isSurfaceReady = MutableStateFlow(false)
    private val localNativeStatus = MutableStateFlow<PojavNativeModuleStatus?>(null)
    private val fpsMetrics = MutableStateFlow(0 to 0f)
    private val statusBanner = MutableStateFlow<String?>(null)

    private var cursorX = 0.0
    private var cursorY = 0.0
    private var windowStartNanos = 0L
    private var windowFrames = 0

    val uiState: StateFlow<GameSurfaceUiState> = combine(
        accountRepository.observeActiveAccount(),
        accountRepository.observePreferences(),
        minecraftLauncher.launchState,
        minecraftLauncher.logs,
        minecraftLauncher.nativeStatus,
        localLayoutOverride,
        isCustomizeMode,
        selectedButtonId,
        isCursorGrabbed,
        surfaceSize,
        isSurfaceReady,
        localNativeStatus,
        fpsMetrics,
        statusBanner
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val account = values[0] as Account?
        val prefs = values[1] as com.example.domain.model.LauncherPreferences
        val launch = values[2] as LaunchProcessState
        @Suppress("UNCHECKED_CAST")
        val logs = values[3] as List<LaunchLogLine>
        val launcherNative = values[4] as PojavNativeModuleStatus
        val customLayout = values[5] as VirtualControlLayoutConfig?
        val customizing = values[6] as Boolean
        val selectedId = values[7] as String?
        val grabbed = values[8] as Boolean
        @Suppress("UNCHECKED_CAST")
        val dims = values[9] as Pair<Int, Int>
        val surfaceReady = values[10] as Boolean
        val overrideStatus = values[11] as PojavNativeModuleStatus?
        @Suppress("UNCHECKED_CAST")
        val fpsPair = values[12] as Pair<Int, Float>
        val banner = values[13] as String?

        val renderer = PojavRendererBackend.fromId(prefs.pojavRenderer)
        val effectiveLayout = customLayout ?: VirtualControlLayoutConfig.fromJsonOrDefault(prefs.virtualControlsJson)
        val effectiveStatus = overrideStatus ?: launcherNative

        GameSurfaceUiState(
            versionId = versionId,
            activeAccount = account,
            rendererBackend = renderer,
            nativeStatus = effectiveStatus,
            launchState = launch,
            logs = logs,
            layoutConfig = effectiveLayout,
            isCustomizeMode = customizing,
            selectedButtonId = selectedId,
            isCursorGrabbed = grabbed,
            isSurfaceReady = surfaceReady,
            surfaceWidth = dims.first,
            surfaceHeight = dims.second,
            fpsOverlayEnabled = prefs.fpsOverlayEnabled,
            currentFps = fpsPair.first,
            frameTimeMs = fpsPair.second,
            allocatedRamMb = prefs.allocatedRamMb,
            activePerformanceProfile = PerformanceProfile.fromId(prefs.performanceProfile),
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameSurfaceUiState(versionId = versionId)
    )

    fun onSurfaceCreated(surface: Surface, width: Int, height: Int) {
        val status = pojavNativeBridge.initializeRuntime(uiState.value.rendererBackend)
        localNativeStatus.value = status
        val attached = pojavNativeBridge.attachSurface(surface, width, height)
        isSurfaceReady.value = attached || width > 0
        surfaceSize.value = width to height
        cursorX = width / 2.0
        cursorY = height / 2.0
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        surfaceSize.value = width to height
        pojavNativeBridge.resizeSurface(width, height)
    }

    fun onSurfaceDestroyed() {
        isSurfaceReady.value = false
        pojavNativeBridge.detachSurface()
    }

    fun stepRenderFrame() {
        if (isSurfaceReady.value) {
            pojavNativeBridge.stepRenderLoop()
        }
    }

    /**
     * Gerçek Choreographer VSYNC kare zaman damgalarından anlık FPS ve kare süresini (ms) hesaplar.
     */
    fun recordFrameTimestamp(frameTimeNanos: Long) {
        if (windowStartNanos == 0L) {
            windowStartNanos = frameTimeNanos
            windowFrames = 0
            return
        }
        windowFrames++
        val elapsedNanos = frameTimeNanos - windowStartNanos
        if (elapsedNanos >= 500_000_000L) {
            val fps = ((windowFrames * 1_000_000_000.0) / elapsedNanos).toInt().coerceAtLeast(1)
            val avgFrameMs = (elapsedNanos / 1_000_000.0f) / windowFrames.coerceAtLeast(1)
            fpsMetrics.value = fps to avgFrameMs
            windowStartNanos = frameTimeNanos
            windowFrames = 0
        }
    }

    fun toggleFpsOverlay() {
        val next = !uiState.value.fpsOverlayEnabled
        viewModelScope.launch {
            accountRepository.updateFpsOverlayEnabled(next)
            statusBanner.value = if (next) "FPS göstergesi açıldı." else "FPS göstergesi gizlendi."
        }
    }

    fun onTouchLookDelta(dx: Float, dy: Float) {
        if (isCustomizeMode.value) return
        val sensitivity = uiState.value.layoutConfig.touchLookSensitivity.toDouble()
        cursorX += dx * sensitivity
        cursorY += dy * sensitivity
        pojavNativeBridge.sendCursorPos(cursorX, cursorY)
    }

    fun onCanvasTap() {
        if (isCustomizeMode.value) return
        val button = if (isCursorGrabbed.value) 0 else 0
        pojavNativeBridge.sendMouseButton(button, true)
        pojavNativeBridge.sendMouseButton(button, false)
    }

    fun onVirtualControlPress(config: VirtualControlButtonConfig, isDown: Boolean) {
        if (isCustomizeMode.value) {
            if (isDown) selectedButtonId.value = config.id
            return
        }
        when (config.kind) {
            VirtualControlKind.KEY -> pojavNativeBridge.sendKeyEvent(config.code, isDown)
            VirtualControlKind.MOUSE_BUTTON -> pojavNativeBridge.sendMouseButton(config.code, isDown)
            VirtualControlKind.TOGGLE_CURSOR_GRAB -> {
                if (isDown) {
                    val next = !isCursorGrabbed.value
                    isCursorGrabbed.value = next
                    pojavNativeBridge.setCursorGrabbed(next)
                    statusBanner.value = if (next) "Fare kilitlendi (FPS bakış)" else "Serbest fare imleci aktif"
                }
            }
        }
    }

    fun onHotbarSlotPressed(slotIndex: Int) {
        if (isCustomizeMode.value) return
        val glfwCode = com.example.domain.model.PojavGlfwKeyCodes.KEY_1 + slotIndex
        pojavNativeBridge.sendKeyEvent(glfwCode, true)
        pojavNativeBridge.sendKeyEvent(glfwCode, false)
    }

    fun toggleCustomizeMode() {
        val next = !isCustomizeMode.value
        isCustomizeMode.value = next
        if (next) {
            localLayoutOverride.value = uiState.value.layoutConfig
            selectedButtonId.value = uiState.value.layoutConfig.buttons.firstOrNull()?.id
        } else {
            selectedButtonId.value = null
        }
    }

    fun moveButton(buttonId: String, deltaXFraction: Float, deltaYFraction: Float) {
        val current = localLayoutOverride.value ?: uiState.value.layoutConfig
        val updated = current.buttons.map { btn ->
            if (btn.id == buttonId) {
                btn.copy(
                    xFraction = (btn.xFraction + deltaXFraction).coerceIn(0.01f, 0.90f),
                    yFraction = (btn.yFraction + deltaYFraction).coerceIn(0.08f, 0.88f)
                )
            } else {
                btn
            }
        }
        localLayoutOverride.value = current.copy(buttons = updated)
        selectedButtonId.value = buttonId
    }

    fun updateSelectedButtonSize(sizeDp: Float) {
        val id = selectedButtonId.value ?: return
        val current = localLayoutOverride.value ?: uiState.value.layoutConfig
        localLayoutOverride.value = current.copy(
            buttons = current.buttons.map {
                if (it.id == id) it.copy(sizeDp = sizeDp.coerceIn(40f, 92f)) else it
            }
        )
    }

    fun updateSelectedButtonOpacity(opacity: Float) {
        val id = selectedButtonId.value ?: return
        val current = localLayoutOverride.value ?: uiState.value.layoutConfig
        localLayoutOverride.value = current.copy(
            buttons = current.buttons.map {
                if (it.id == id) it.copy(opacity = opacity.coerceIn(0.25f, 1.0f)) else it
            }
        )
    }

    fun resetControlsLayout() {
        val defaultCfg = VirtualControlLayoutConfig()
        localLayoutOverride.value = defaultCfg
        viewModelScope.launch {
            accountRepository.updateVirtualControlsJson(defaultCfg.toJsonString())
            statusBanner.value = "Sanal kontrol düzeni varsayılana sıfırlandı."
        }
    }

    fun saveControlsLayout() {
        val cfg = localLayoutOverride.value ?: uiState.value.layoutConfig
        viewModelScope.launch {
            accountRepository.updateVirtualControlsJson(cfg.toJsonString())
            isCustomizeMode.value = false
            selectedButtonId.value = null
            statusBanner.value = "Özel kontrol düzeni kaydedildi."
        }
    }

    fun selectRenderer(backend: PojavRendererBackend) {
        viewModelScope.launch {
            accountRepository.updatePojavRenderer(backend.id)
            localNativeStatus.value = pojavNativeBridge.initializeRuntime(backend)
            statusBanner.value = "Renderer güncellendi: ${backend.displayName}"
        }
    }

    fun startMinecraftProcess() {
        val account = uiState.value.activeAccount ?: return
        viewModelScope.launch {
            accountRepository.observePreferences().collect { prefs ->
                minecraftLauncher.launch(versionId, account, prefs)
                return@collect
            }
        }
    }

    fun stopMinecraftProcess() {
        minecraftLauncher.stop()
    }

    fun clearStatusBanner() {
        statusBanner.value = null
    }

    override fun onCleared() {
        pojavNativeBridge.detachSurface()
        super.onCleared()
    }
}
