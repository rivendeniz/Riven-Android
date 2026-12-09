package com.example.ui.screens.performance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DeviceHardwareInfo
import com.example.domain.model.HardwareTier
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.RecommendedPerformanceSettings
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.NeonGlowButton
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Akıllı Performans Motoru Ekranı:
 * - Cihaz donanım analizi (CPU, RAM, GPU/GLES, Android, ekran çözünürlüğü)
 * - 4 Profil seçici (Pil Tasarrufu / Dengeli / Performans / Ultra)
 * - Otomatik FPS ve options.txt ayar önizleme + Xmx önerisi
 * - Oyun içi FPS overlay anahtarı
 */
@Composable
fun PerformanceScreen(
    onBack: () -> Unit,
    viewModel: PerformanceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("performance_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Üst Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("performance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column {
                        Text(
                            text = "Akıllı Performans Motoru",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Donanım analizi, FPS profilleri ve otomatik options.txt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = viewModel::refreshDeviceAnalysis,
                    enabled = !uiState.isAnalyzing,
                    modifier = Modifier.testTag("performance_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Analizi Yenile",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (uiState.isAnalyzing && uiState.hardwareInfo == null) {
                GlassmorphismCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Cihaz donanımı ve GPU/GLES özellikleri analiz ediliyor...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                uiState.hardwareInfo?.let { hw ->
                    DeviceHardwareAnalysisCard(hardware = hw)
                }

                // Performans Profilleri Seçici (Pil Tasarrufu / Dengeli / Performans / Ultra)
                Text(
                    text = "Performans Profilleri",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PerformanceProfile.entries.forEach { profile ->
                        val isSelected = uiState.selectedProfile == profile
                        val isRecommended = uiState.recommendedProfile == profile
                        val isActiveApplied = uiState.preferences.performanceProfile.equals(profile.id, ignoreCase = true)
                        ProfileOptionCard(
                            profile = profile,
                            isSelected = isSelected,
                            isRecommended = isRecommended,
                            isActiveApplied = isActiveApplied,
                            onSelect = { viewModel.selectProfile(profile) },
                            onQuickApply = { viewModel.applyProfile(profile) }
                        )
                    }
                }

                // Hesaplanan Otomatik Ayarlar & options.txt Önizleme Kartı
                uiState.previewSettings?.let { settings ->
                    RecommendedOptionsPreviewCard(
                        settings = settings,
                        applySuggestedXmx = uiState.applySuggestedXmx,
                        onToggleApplyXmx = viewModel::setApplySuggestedXmx,
                        optionsPath = uiState.lastAppliedOptionsPath
                    )
                }

                // Oyun İçi FPS Overlay Ayarı
                GlassmorphismCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Oyun İçi FPS Overlay",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Oyun penceresi üzerinde anlık FPS, kare süresi ve RAM göstergesi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = uiState.preferences.fpsOverlayEnabled,
                            onCheckedChange = viewModel::setFpsOverlayEnabled,
                            modifier = Modifier.testTag("performance_fps_overlay_switch")
                        )
                    }
                }

                // Tek Tıkla Uygula Butonu
                NeonGlowButton(
                    text = if (uiState.isApplying) {
                        "options.txt Yazılıyor..."
                    } else {
                        "${uiState.selectedProfile.displayName} Profilini Tek Tıkla Uygula"
                    },
                    icon = Icons.Filled.Tune,
                    enabled = !uiState.isApplying && uiState.previewSettings != null,
                    onClick = { viewModel.applyProfile() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    testTag = "apply_performance_profile_button"
                )

                Spacer(modifier = Modifier.height(24.dp))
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
private fun DeviceHardwareAnalysisCard(hardware: DeviceHardwareInfo) {
    val tierColor = when (hardware.hardwareTier) {
        HardwareTier.FLAGSHIP, HardwareTier.HIGH -> StatusSuccess
        HardwareTier.MID -> MaterialTheme.colorScheme.primary
        HardwareTier.LOW -> StatusWarning
    }
    val usedRamMb = (hardware.totalRamMb - hardware.availableRamMb).coerceAtLeast(0)
    val ramUsageFraction = (usedRamMb.toFloat() / hardware.totalRamMb.toFloat()).coerceIn(0f, 1f)

    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_hardware_card"),
        accentColor = tierColor,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeveloperBoard,
                    contentDescription = null,
                    tint = tierColor
                )
                Column {
                    Text(
                        text = hardware.deviceModel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "SoC: ${hardware.socOrHardware} • ${hardware.androidVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = tierColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, tierColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = hardware.hardwareTier.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tierColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // RAM Göstergesi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Sistem Belleği (RAM)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${hardware.availableRamMb} MB boş / ${hardware.totalRamMb} MB toplam",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ramUsageFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // CPU / GPU / Ekran Detay Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HardwareMetricCell(
                    label = "CPU & Mimari",
                    value = "${hardware.cpuCores} Çekirdek • ${hardware.primaryAbi}",
                    modifier = Modifier.weight(1f)
                )
                HardwareMetricCell(
                    label = "Ekran & Hz",
                    value = "${hardware.screenWidthPx}x${hardware.screenHeightPx} @ ${hardware.refreshRateHz}Hz",
                    modifier = Modifier.weight(1f)
                )
            }
            HardwareMetricCell(
                label = "GPU & Grafik Sürücüsü (${hardware.glesVersion})",
                value = "${hardware.gpuRenderer} (${hardware.gpuVendor})",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HardwareMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileOptionCard(
    profile: PerformanceProfile,
    isSelected: Boolean,
    isRecommended: Boolean,
    isActiveApplied: Boolean,
    onSelect: () -> Unit,
    onQuickApply: () -> Unit
) {
    val icon = when (profile) {
        PerformanceProfile.BATTERY_SAVER -> Icons.Filled.BatterySaver
        PerformanceProfile.BALANCED -> Icons.Filled.Speed
        PerformanceProfile.PERFORMANCE -> Icons.Filled.Bolt
        PerformanceProfile.ULTRA -> Icons.Filled.RocketLaunch
    }
    val accent = when (profile) {
        PerformanceProfile.BATTERY_SAVER -> StatusSuccess
        PerformanceProfile.BALANCED -> MaterialTheme.colorScheme.primary
        PerformanceProfile.PERFORMANCE -> StatusWarning
        PerformanceProfile.ULTRA -> MaterialTheme.colorScheme.secondary
    }

    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_card_${profile.id.lowercase()}"),
        accentColor = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(14.dp),
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isRecommended) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "Önerilen",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isActiveApplied) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Aktif Profil",
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onQuickApply,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("quick_apply_${profile.id.lowercase()}")
            ) {
                Text("Uygula")
            }
        }
    }
}

@Composable
private fun RecommendedOptionsPreviewCard(
    settings: RecommendedPerformanceSettings,
    applySuggestedXmx: Boolean,
    onToggleApplyXmx: (Boolean) -> Unit,
    optionsPath: String?
) {
    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recommended_options_card"),
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Önerilen Ayarlar (${settings.profile.displayName})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "options.txt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val rows = listOf(
            "Görüş Mesafesi (Render)" to "${settings.renderDistance} Chunk" to ("Simülasyon Mesafesi" to "${settings.simulationDistance} Chunk"),
            "Grafik Kalitesi" to settings.graphicsMode.label to ("FPS Sınırı" to settings.fpsCapDisplay),
            "Parçacıklar" to settings.particles.label to ("Mipmap Seviyesi" to "${settings.mipmapLevels}x"),
            "Varlık Gölgeleri" to (if (settings.entityShadows) "Açık" else "Kapalı") to ("Bulutlar" to settings.cloudsMode.label)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (left, right) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HardwareMetricCell(label = left.first, value = left.second, modifier = Modifier.weight(1f))
                    HardwareMetricCell(label = right.first, value = right.second, modifier = Modifier.weight(1f))
                }
            }
            HardwareMetricCell(
                label = "Chunk Builder",
                value = settings.chunkBuilder.label,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(imageVector = Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Önerilen JVM RAM (-Xmx): ${settings.suggestedXmxMb} MB",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Uygularken otomatik RAM tahsisini de güncelle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = applySuggestedXmx,
                onCheckedChange = onToggleApplyXmx
            )
        }

        if (!optionsPath.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hedef dosya: $optionsPath",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
