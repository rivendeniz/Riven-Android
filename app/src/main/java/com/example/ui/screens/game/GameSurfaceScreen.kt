package com.example.ui.screens.game

import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.minecraft.LaunchProcessState
import com.example.data.nativebridge.PojavRendererBackend
import com.example.domain.model.VirtualControlButtonConfig
import com.example.ui.components.GlassmorphismCard
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * PojavLauncher (GPL-3.0) Surface Render & Özelleştirilebilir Sanal Kontrol Ekranı.
 * - Android SurfaceView üzerinden ANativeWindow + EGL ES 3.x / GL4ES köprüsü
 * - Dokunmatik -> fare bakışı / tıklama yönlendirmesi
 * - Özelleştirilebilir WASD, fare, zıplama, eğilme ve 1-9 Hotbar düzeni
 */
@Composable
fun GameSurfaceScreen(
    onBack: () -> Unit,
    onNavigateToLicense: () -> Unit,
    viewModel: GameSurfaceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showMiniConsole by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Surface aktifken render adımı / GLFW event tüketim döngüsü
    LaunchedEffect(uiState.isSurfaceReady) {
        while (isActive && uiState.isSurfaceReady) {
            viewModel.stepRenderFrame()
            delay(16L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.onSurfaceDestroyed()
        }
    }

    // Oyun içi FPS göstergesi aktifken Choreographer kare zamanlarını ölç
    DisposableEffect(uiState.fpsOverlayEnabled) {
        if (!uiState.fpsOverlayEnabled) {
            onDispose { }
        } else {
            val choreographer = Choreographer.getInstance()
            val callback = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    viewModel.recordFrameTimestamp(frameTimeNanos)
                    choreographer.postFrameCallback(this)
                }
            }
            choreographer.postFrameCallback(callback)
            onDispose {
                choreographer.removeFrameCallback(callback)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("game_surface_screen")
    ) {
        // 1. Alt Katman: Gerçek Android SurfaceView (Pojav ANativeWindow + GLES3/GL4ES)
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            viewModel.onSurfaceCreated(holder.surface, width.coerceAtLeast(1), height.coerceAtLeast(1))
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            viewModel.onSurfaceChanged(width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            viewModel.onSurfaceDestroyed()
                        }
                    })
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.isCustomizeMode) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.onTouchLookDelta(dragAmount.x, dragAmount.y)
                    }
                }
                .pointerInput(uiState.isCustomizeMode) {
                    detectTapGestures {
                        viewModel.onCanvasTap()
                    }
                }
                .testTag("pojav_android_surface")
        )

        // 2. Orta Katman: Pojav Native Durum & Sanal Kontroller Katmanı
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val containerHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

            // Surface merkezinde Pojav GL Shim / Durum bilgi kartı (süreç henüz başlamadıysa)
            if (uiState.launchState !is LaunchProcessState.Running && !uiState.isCustomizeMode) {
                GlassmorphismCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Text(
                        text = "Minecraft ${uiState.versionId} • ${uiState.rendererBackend.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val bridgeLabel = if (uiState.nativeStatus.bridgeLoaded) {
                        "JNI Köprüsü Aktif (${uiState.surfaceWidth}x${uiState.surfaceHeight})"
                    } else {
                        "JNI İskeleti Hazır (Pojav prebuilt .so bekleniyor)"
                    }
                    Text(
                        text = bridgeLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (uiState.nativeStatus.missingPojavModules.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "jniLibs modülleri: ${uiState.nativeStatus.missingPojavModules.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = viewModel::startMinecraftProcess,
                            enabled = uiState.activeAccount != null,
                            modifier = Modifier.testTag("surface_start_jvm_button")
                        ) {
                            Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Başlat")
                        }
                        OutlinedButton(onClick = onNavigateToLicense) {
                            Icon(imageVector = Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GPL-3.0")
                        }
                    }
                }
            }

            // Özelleştirilebilir Sanal Kontrol Butonları (WASD, Fare, Zıpla, Eğil, ESC, Sohbet)
            uiState.layoutConfig.buttons.forEach { btnConfig ->
                VirtualControlOverlayButton(
                    config = btnConfig,
                    containerWidthPx = containerWidthPx,
                    containerHeightPx = containerHeightPx,
                    isCustomizeMode = uiState.isCustomizeMode,
                    isSelected = uiState.selectedButtonId == btnConfig.id,
                    onPressStateChanged = { isDown ->
                        viewModel.onVirtualControlPress(btnConfig, isDown)
                    },
                    onDragged = { dxPx, dyPx ->
                        if (containerWidthPx > 0f && containerHeightPx > 0f) {
                            viewModel.moveButton(
                                buttonId = btnConfig.id,
                                deltaXFraction = dxPx / containerWidthPx,
                                deltaYFraction = dyPx / containerHeightPx
                            )
                        }
                    }
                )
            }

            // Alt Orta Hotbar (1–9)
            if (!uiState.isCustomizeMode) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBlack.copy(alpha = 0.65f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("virtual_hotbar_row"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (0 until 9).forEach { slot ->
                        Surface(
                            onClick = { viewModel.onHotbarSlotPressed(slot) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("hotbar_slot_${slot + 1}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${slot + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Üst HUD Kontrol Çubuğu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("game_surface_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = Color.White
                        )
                    }
                }

                // Renderer Seçici Döngüsü (GL4ES -> Zink -> ANGLE)
                Surface(
                    onClick = {
                        val backends = PojavRendererBackend.entries
                        val next = backends[(backends.indexOf(uiState.rendererBackend) + 1) % backends.size]
                        viewModel.selectRenderer(next)
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = ObsidianBlack.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("renderer_cycle_chip")
                ) {
                    Text(
                        text = uiState.rendererBackend.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.fpsOverlayEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    IconButton(
                        onClick = viewModel::toggleFpsOverlay,
                        modifier = Modifier.testTag("toggle_fps_overlay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "FPS Göstergesi",
                            tint = if (uiState.fpsOverlayEnabled) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isCustomizeMode) StatusSuccess else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    IconButton(
                        onClick = viewModel::toggleCustomizeMode,
                        modifier = Modifier.testTag("customize_controls_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isCustomizeMode) Icons.Filled.Check else Icons.Filled.Tune,
                            contentDescription = "Kontrolleri Özelleştir",
                            tint = if (uiState.isCustomizeMode) StatusSuccess else Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    IconButton(
                        onClick = { showMiniConsole = !showMiniConsole },
                        modifier = Modifier.testTag("toggle_mini_console_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = "Canlı Log",
                            tint = if (showMiniConsole) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                }

                if (uiState.launchState is LaunchProcessState.Running) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                    ) {
                        IconButton(onClick = viewModel::stopMinecraftProcess) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Oyunu Durdur",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 4. Kontrol Özelleştirme Paneli (Seçili buton boyut/şeffaflık + Kaydet/Sıfırla)
        if (uiState.isCustomizeMode) {
            val selectedBtn = uiState.layoutConfig.buttons.firstOrNull { it.id == uiState.selectedButtonId }
            GlassmorphismCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
                    .fillMaxWidth()
                    .testTag("customize_controls_panel"),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedBtn?.let { "Seçili: ${it.label} (Sürükleyerek taşı)" }
                            ?: "Bir butona dokun veya sürükle",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = viewModel::resetControlsLayout,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sıfırla")
                        }
                        Button(
                            onClick = viewModel::saveControlsLayout,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("save_controls_layout_button")
                        ) {
                            Text("Kaydet")
                        }
                    }
                }

                if (selectedBtn != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Boyut: ${selectedBtn.sizeDp.roundToInt()} dp",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = selectedBtn.sizeDp,
                                onValueChange = viewModel::updateSelectedButtonSize,
                                valueRange = 40f..92f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Şeffaflık: ${(selectedBtn.opacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = selectedBtn.opacity,
                                onValueChange = viewModel::updateSelectedButtonOpacity,
                                valueRange = 0.25f..1.0f
                            )
                        }
                    }
                }
            }
        }

        // 5. Oyun İçi Canlı FPS Overlay HUD
        if (uiState.fpsOverlayEnabled && !uiState.isCustomizeMode) {
            val fpsColor = when {
                uiState.currentFps >= 50 -> StatusSuccess
                uiState.currentFps >= 28 -> StatusWarning
                uiState.currentFps == 0 -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.error
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 64.dp, start = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack.copy(alpha = 0.76f))
                    .border(1.dp, fpsColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("in_game_fps_overlay")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.currentFps > 0) "${uiState.currentFps} FPS" else "-- FPS",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = fpsColor
                    )
                    Text(
                        text = String.format("%.1f ms", uiState.frameTimeMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFFE6ECF8)
                    )
                }
                Text(
                    text = "${uiState.activePerformanceProfile.displayName} • ${uiState.rendererBackend.displayName} • Xmx ${uiState.allocatedRamMb}M",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 6. Mini Canlı Log Çekmecesi
        if (showMiniConsole && !uiState.isCustomizeMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 12.dp)
                    .size(width = 300.dp, height = 180.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack.copy(alpha = 0.88f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "Canlı Pojav / JVM Logları",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(uiState.logs.takeLast(40)) { line ->
                        Text(
                            text = "[${line.timestamp}] ${line.message}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            ),
                            color = Color(0xFFE6ECF8)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun VirtualControlOverlayButton(
    config: VirtualControlButtonConfig,
    containerWidthPx: Float,
    containerHeightPx: Float,
    isCustomizeMode: Boolean,
    isSelected: Boolean,
    onPressStateChanged: (Boolean) -> Unit,
    onDragged: (Float, Float) -> Unit
) {
    val offsetX = (config.xFraction * containerWidthPx).roundToInt()
    val offsetY = (config.yFraction * containerHeightPx).roundToInt()
    val borderColor = when {
        isSelected -> StatusSuccess
        isCustomizeMode -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    }

    val interactionModifier = if (isCustomizeMode) {
        Modifier
            .pointerInput(config.id, isCustomizeMode) {
                detectTapGestures { onPressStateChanged(true) }
            }
            .pointerInput(config.id, isCustomizeMode) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragged(dragAmount.x, dragAmount.y)
                }
            }
    } else {
        Modifier.pointerInput(config.id, isCustomizeMode) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                onPressStateChanged(true)
                do {
                    val event = awaitPointerEvent()
                } while (event.changes.any { it.pressed })
                onPressStateChanged(false)
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(config.sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBlack.copy(alpha = config.opacity * 0.72f))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .then(interactionModifier)
            .testTag("virtual_btn_${config.id}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = config.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = Color.White.copy(alpha = config.opacity.coerceAtLeast(0.45f))
        )
    }
}
