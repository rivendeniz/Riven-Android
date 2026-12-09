package com.example.ui.screens.launch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.minecraft.LaunchProcessState
import com.example.data.minecraft.LogStream
import com.example.data.tools.CrashQuickAction
import com.example.data.tools.CrashSeverity
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.NeonGlowButton
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch

/**
 * Oyun başlatma ve canlı JVM log (stdout/stderr) + Crash Log Analizi ekranı.
 */
@Composable
fun LaunchConsoleScreen(
    onBack: () -> Unit,
    onNavigateToAddAccount: () -> Unit,
    onOpenGameSurface: (String) -> Unit = {},
    onNavigateToJavaSettings: () -> Unit = {},
    onNavigateToPerformance: () -> Unit = {},
    onNavigateToMods: () -> Unit = {},
    viewModel: LaunchConsoleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.logs.size) {
        if (uiState.logs.isNotEmpty()) {
            listState.animateScrollToItem(uiState.logs.lastIndex)
        }
    }

    LaunchedEffect(uiState.launchState) {
        val st = uiState.launchState
        if (st is LaunchProcessState.Failed ||
            (st is LaunchProcessState.Exited && st.exitCode != 0 && st.exitCode != -1)
        ) {
            viewModel.analyzeCurrentLogs()
        }
    }

    val isRunning = uiState.launchState is LaunchProcessState.Running ||
        uiState.launchState is LaunchProcessState.Preparing

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter)
                .testTag("launch_console_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Üst Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("launch_console_back_button")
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
                            text = "Minecraft ${uiState.versionId}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.requiredJava.displayName} • -Xmx${uiState.preferences.allocatedRamMb}M",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                LaunchStatusBadge(state = uiState.launchState)
            }

            if (!uiState.serverHost.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NeonEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Dns,
                            contentDescription = null,
                            tint = NeonEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hızlı Katılım Hedefi: ${uiState.serverHost}:${uiState.serverPort}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = NeonEmerald
                        )
                    }
                }
            }

            // Oturum & Kontrol Kartı
            GlassmorphismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.activeAccount?.let {
                                "Oyuncu: ${it.username} (${it.type.name})"
                            } ?: "Aktif hesap yok",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ana sınıf: net.minecraft.client.main.Main",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = viewModel::analyzeCurrentLogs,
                            modifier = Modifier.testTag("console_analyze_crash_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BugReport,
                                contentDescription = "Crash Analizi",
                                tint = NeonMagenta
                            )
                        }
                        IconButton(
                            onClick = {
                                val raw = uiState.logs.joinToString("\n") {
                                    "[${it.timestamp}][${it.stream.name}] ${it.message}"
                                }
                                clipboard.setText(AnnotatedString(raw))
                                scope.launch { snackbarHostState.showSnackbar("Loglar panoya kopyalandı") }
                            },
                            modifier = Modifier.testTag("copy_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Logu Kopyala",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = viewModel::clearLogs,
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Logu Temizle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (uiState.activeAccount == null) {
                    OutlinedButton(
                        onClick = onNavigateToAddAccount,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Başlatmak için önce hesap ekleyin")
                    }
                } else if (isRunning) {
                    Button(
                        onClick = viewModel::stopLaunch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("stop_game_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SÜRECİ DURDUR")
                    }
                } else {
                    NeonGlowButton(
                        text = if (uiState.serverHost.isNullOrBlank()) "JVM İLE BAŞLAT" else "SUNUCUYA BAĞLAN",
                        icon = Icons.Filled.PlayArrow,
                        onClick = viewModel::startLaunch,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_jvm_launch_button"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { onOpenGameSurface(uiState.versionId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_game_surface_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Oyun Penceresi & Sanal Kontroller (Pojav Surface)")
                }
            }

            // Crash Analizi Sonuç Kartı
            if (uiState.crashDiagnoses.isNotEmpty()) {
                val topDiag = uiState.crashDiagnoses.first()
                val sevColor = when (topDiag.severity) {
                    CrashSeverity.CRITICAL -> StatusError
                    CrashSeverity.HIGH -> StatusWarning
                    CrashSeverity.MEDIUM -> MaterialTheme.colorScheme.secondary
                    CrashSeverity.INFO -> MaterialTheme.colorScheme.primary
                }
                GlassmorphismCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("console_crash_diagnosis_card"),
                    accentColor = sevColor,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${topDiag.severity.label}] ${topDiag.issueTitle}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = sevColor,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::dismissDiagnoses, modifier = Modifier.size(28.dp)) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "Kapat", modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = topDiag.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    topDiag.recommendations.firstOrNull()?.let { rec ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Öneri: $rec",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (topDiag.quickAction != CrashQuickAction.NONE) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                when (topDiag.quickAction) {
                                    CrashQuickAction.OPEN_JAVA_SETTINGS -> onNavigateToJavaSettings()
                                    CrashQuickAction.OPEN_PERFORMANCE -> onNavigateToPerformance()
                                    CrashQuickAction.OPEN_MODS -> onNavigateToMods()
                                    CrashQuickAction.NONE -> Unit
                                }
                            }
                        ) {
                            Text(topDiag.quickAction.label)
                        }
                    }
                }
            }

            // Canlı stdout/stderr Log Terminali
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBlack.copy(alpha = 0.92f))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "CANLI JVM ÇIKTISI (stdout / stderr)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.logs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JVM başlatıldığında canlı loglar burada akacaktır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("live_log_list"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(uiState.logs) { line ->
                            val lineColor = when (line.stream) {
                                LogStream.INFO -> MaterialTheme.colorScheme.primary
                                LogStream.STDOUT -> Color(0xFFE6ECF8)
                                LogStream.STDERR -> StatusError
                                LogStream.WARN -> StatusWarning
                            }
                            Text(
                                text = "[${line.timestamp}] [${line.stream.name}] ${line.message}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                ),
                                color = lineColor
                            )
                        }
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
private fun LaunchStatusBadge(state: LaunchProcessState) {
    val (label, color) = when (state) {
        LaunchProcessState.Idle -> "Hazır" to MaterialTheme.colorScheme.onSurfaceVariant
        is LaunchProcessState.Preparing -> "Hazırlanıyor" to MaterialTheme.colorScheme.primary
        is LaunchProcessState.Running -> "Çalışıyor (${state.pid})" to StatusSuccess
        is LaunchProcessState.Exited -> "Bitti (${state.exitCode})" to MaterialTheme.colorScheme.secondary
        is LaunchProcessState.Failed -> "Hata" to StatusError
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
