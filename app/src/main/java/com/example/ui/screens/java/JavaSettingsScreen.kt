package com.example.ui.screens.java

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.JavaDownloadState
import com.example.domain.model.JavaMajorVersion
import com.example.domain.model.JavaRuntimeInfo
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.NeonGlowButton
import kotlin.math.roundToInt

/**
 * Java Ayarları ve Otomatik JRE Kurulum Ekranı:
 * - Minecraft sürümüne göre otomatik Java tespiti (Java 8 / 17 / 21 / 25)
 * - PojavLauncher ARM64 tar.gz indirme, duraklat/devam, Foreground Service bildirimi
 * - RAM ayırma slider'ı (-Xmx/-Xms) ve otomatik G1GC bayrak optimizasyonu
 * - İleri düzey JVM argüman girişi
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JavaSettingsScreen(
    onBack: () -> Unit,
    viewModel: JavaSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Bildirim izni verilse de reddedilse de Foreground Service başlatılır
        pendingAction?.invoke()
        pendingAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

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
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .testTag("java_settings_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Üst Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("java_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Java Ayarları",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "ARM64 JRE Yöneticisi & JVM Optimizasyonu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = viewModel::refreshRuntimes,
                    modifier = Modifier.testTag("java_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Runtime Tara",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 1. Otomatik Java Sürüm Tespiti & Seçim Kartı
            GlassmorphismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Otomatik Java Sürüm Tespiti",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = uiState.testMinecraftVersion,
                    onValueChange = viewModel::onTestMinecraftVersionChanged,
                    label = { Text("Minecraft Sürümü (Sürüm eşleştirme)") },
                    placeholder = { Text("1.16.5, 1.20.4, 1.21.11, 1.22") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mc_version_java_test_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Hızlı sürüm önayar çipleri
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("1.12.2", "1.16.5", "1.20.4", "1.20.5", "1.21.11", "1.22").forEach { ver ->
                        FilterChip(
                            selected = uiState.testMinecraftVersion == ver,
                            onClick = { viewModel.onTestMinecraftVersionChanged(ver) },
                            label = { Text(ver) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Önerilen JVM:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${uiState.detectedJavaForTestVersion.displayName} (${uiState.detectedJavaForTestVersion.mcRangeLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Manuel veya Otomatik Java Seçimi
                Text(
                    text = "Aktif Çalışma Zamanı Seçimi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val override = uiState.preferences.selectedJavaOverride
                    FilterChip(
                        selected = override == null,
                        onClick = { viewModel.selectJavaOverride(null) },
                        label = { Text("Otomatik") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        )
                    )
                    JavaMajorVersion.entries.forEach { ver ->
                        FilterChip(
                            selected = override == ver.major,
                            onClick = { viewModel.selectJavaOverride(ver.major) },
                            label = { Text("Java ${ver.major}") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                NeonGlowButton(
                    text = "OTOMATİK DOĞRULA VE İNDİR",
                    icon = Icons.Filled.Download,
                    onClick = {
                        runWithNotificationPermission {
                            viewModel.ensureRequiredJavaForSelectedMc()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "auto_install_java_button"
                )
            }

            // 2. Yüklü & İndirilebilir JRE Runtime Kartları (8, 17, 21, 25)
            Text(
                text = "JVM Çalışma Zamanları (ARM64)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            uiState.runtimes.forEach { runtime ->
                JavaRuntimeCard(
                    runtime = runtime,
                    downloadState = uiState.downloadStates[runtime.version] ?: JavaDownloadState.Idle,
                    onDownloadOrResume = {
                        runWithNotificationPermission {
                            viewModel.startOrResumeDownload(runtime.version)
                        }
                    },
                    onPause = { viewModel.pauseDownload(runtime.version) },
                    onCancel = { viewModel.cancelDownload(runtime.version) },
                    onDelete = { viewModel.deleteRuntime(runtime.version) }
                )
            }

            // 3. RAM Ayırma Slider'ı (-Xmx / -Xms)
            GlassmorphismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Bellek Ayırma (-Xmx)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${uiState.preferences.allocatedRamMb} MB",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val maxSliderRam = uiState.deviceTotalRamMb.coerceIn(4096, 12288).toFloat()
                Slider(
                    value = uiState.preferences.allocatedRamMb.toFloat().coerceIn(512f, maxSliderRam),
                    onValueChange = { raw ->
                        val stepped = (raw / 256f).roundToInt() * 256
                        viewModel.setAllocatedRam(stepped)
                    },
                    valueRange = 512f..maxSliderRam,
                    modifier = Modifier.testTag("java_ram_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "-Xms${uiState.previewLaunchConfig?.xmsMb ?: 512}M / -Xmx${uiState.preferences.allocatedRamMb}M",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Cihaz RAM: ${uiState.deviceTotalRamMb} MB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // 4. Otomatik G1GC Optimizasyonu ve İleri Düzey JVM Argümanları
            GlassmorphismCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = MaterialTheme.colorScheme.secondary,
                contentPadding = PaddingValues(18.dp)
            ) {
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
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = "Otomatik G1GC Optimizasyonu",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cihaz RAM kapasitesine göre GC bayraklarını otomatik ayarlar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = uiState.preferences.autoGcOptimization,
                        onCheckedChange = viewModel::setAutoGcOptimization,
                        modifier = Modifier.testTag("auto_gc_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = uiState.preferences.customJvmArgs,
                    onValueChange = viewModel::setCustomJvmArgs,
                    label = { Text("İleri Düzey JVM Argümanları") },
                    placeholder = { Text("-XX:+UseStringDeduplication -Dfml.ignoreInvalidMinecraftCertificates=true") },
                    minLines = 2,
                    maxLines = 4,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_jvm_args_input")
                )

                val preview = uiState.previewLaunchConfig
                if (preview != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "ÜRETİLEN ORTAM & GC BAYRAKLARI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "JAVA_HOME=${preview.javaHome}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (listOf("-Xms${preview.xmsMb}M", "-Xmx${preview.xmxMb}M") + preview.gcFlags).forEach { flag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = flag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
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
private fun JavaRuntimeCard(
    runtime: JavaRuntimeInfo,
    downloadState: JavaDownloadState,
    onDownloadOrResume: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("java_runtime_card_${runtime.version.major}"),
        accentColor = if (runtime.isInstalled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondary
        },
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = runtime.version.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (runtime.isInstalled) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Kurulu",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${runtime.version.mcRangeLabel} • ${runtime.architecture}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (runtime.isInstalled) {
                    val sizeMb = runtime.sizeBytes / (1024f * 1024f)
                    val versionDetail = runtime.detectedFullVersion?.let { "v$it • " } ?: ""
                    Text(
                        text = "${versionDetail}${String.format("%.1f MB", sizeMb)} • data/runtime/${runtime.version.folderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            when (downloadState) {
                is JavaDownloadState.Downloading -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier.testTag("pause_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Duraklat",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "İptal",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                is JavaDownloadState.Paused -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onDownloadOrResume,
                            modifier = Modifier.testTag("resume_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Devam Et",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_paused_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "İptal",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                is JavaDownloadState.Extracting -> {
                    Text(
                        text = "Çıkarılıyor...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                else -> {
                    if (runtime.isInstalled) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Runtime Sil",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDownloadOrResume,
                            modifier = Modifier.testTag("download_java_${runtime.version.major}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("İndir")
                        }
                    }
                }
            }
        }

        // İndirme / Çıkarma İlerleme Çubuğu
        when (downloadState) {
            is JavaDownloadState.Downloading -> {
                Spacer(modifier = Modifier.height(10.dp))
                if (downloadState.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { downloadState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        strokeCap = StrokeCap.Round
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val dlMb = downloadState.downloadedBytes / (1024f * 1024f)
                val totMb = downloadState.totalBytes / (1024f * 1024f)
                val speedMb = downloadState.speedBytesPerSec / (1024f * 1024f)
                Text(
                    text = if (downloadState.totalBytes > 0L) {
                        String.format("%.1f / %.1f MB • %.2f MB/s", dlMb, totMb, speedMb)
                    } else {
                        String.format("%.1f MB indirildi • %.2f MB/s", dlMb, speedMb)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            is JavaDownloadState.Paused -> {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { downloadState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Duraklatıldı — devam etmek için oynat simgesine dokunun",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            is JavaDownloadState.Extracting -> {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "tar.gz arşivi açılıyor (${downloadState.entriesExtracted} dosya)...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            is JavaDownloadState.Error -> {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = downloadState.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            else -> Unit
        }
    }
}
