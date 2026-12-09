package com.example.ui.screens.tools

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.tools.AppUpdateStatus
import com.example.data.tools.CrashQuickAction
import com.example.data.tools.CrashSeverity
import com.example.domain.model.DownloadFormatters
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Riven Araçlar & Tanılama Ekranı:
 * - Dünya / Ayar / Mod ZIP Yedekleme ve Geri Yükleme (SAF)
 * - Crash Log Analizi + Hızlı Çözüm Önerileri
 * - Uygulama İçi Güncelleme Denetimi
 */
@Composable
fun ToolsScreen(
    onBack: () -> Unit,
    onNavigateToJavaSettings: () -> Unit,
    onNavigateToPerformance: () -> Unit,
    onNavigateToMods: () -> Unit,
    viewModel: ToolsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importBackup(it) }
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
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("tools_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("tools_back_button")) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                VibrantIconBadge(
                    icon = Icons.Filled.BuildCircle,
                    accentColor = NeonMagenta,
                    secondaryColor = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Araçlar & Tanılama",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Yedekleme, Crash Analizi ve Sürüm Denetimi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 1. Yedekleme & Geri Yükleme Kartı
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_backup_card"),
                accentColor = NeonEmerald,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Archive, contentDescription = null, tint = NeonEmerald)
                    Column {
                        Text(
                            text = stringResource(R.string.backup_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Dünyalar (saves/), modlar (mods/) ve ayarları şifresiz .zip olarak dışa/içe aktarın",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = uiState.includeWorldsInBackup, onCheckedChange = viewModel::setIncludeWorlds)
                    Text("Dünyalar", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(12.dp))
                    Checkbox(checked = uiState.includeModsInBackup, onCheckedChange = viewModel::setIncludeMods)
                    Text("Modlar", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(12.dp))
                    Checkbox(checked = uiState.includeSettingsInBackup, onCheckedChange = viewModel::setIncludeSettings)
                    Text("Ayarlar", style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            exportLauncher.launch("riven_backup_${System.currentTimeMillis() / 1000}.zip")
                        },
                        enabled = !uiState.isBackupBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_export_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ZIP Yedek Al")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        },
                        enabled = !uiState.isBackupBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_import_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Geri Yükle")
                    }
                }

                uiState.lastBackupSummary?.let { summary ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Son işlem: ${summary.fileCount} dosya (${DownloadFormatters.formatBytes(summary.totalBytes)}) • ${summary.includedSections.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonEmerald
                    )
                }
            }

            // 2. Crash Log Analizi + Öneri Kartı
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_crash_analyzer_card"),
                accentColor = NeonMagenta,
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
                        Icon(imageVector = Icons.Filled.BugReport, contentDescription = null, tint = NeonMagenta)
                        Column {
                            Text(
                                text = stringResource(R.string.crash_analyzer_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (uiState.crashSourceLabel.isNotBlank()) {
                                Text(
                                    text = "Kaynak: ${uiState.crashSourceLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    IconButton(onClick = viewModel::loadFromLauncherLogsOrDisk) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Raporu Yenile", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = uiState.crashInputText,
                    onValueChange = viewModel::onCrashTextChanged,
                    label = { Text("Crash / JVM Log Metni") },
                    placeholder = { Text("Log metnini buraya yapıştırın veya yenile butonuna basın...") },
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = viewModel::analyzeCurrentText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analyze_crash_button")
                ) {
                    Text("Logu Analiz Et")
                }

                Spacer(modifier = Modifier.height(12.dp))

                uiState.diagnoses.forEach { diag ->
                    val sevColor = when (diag.severity) {
                        CrashSeverity.CRITICAL -> StatusError
                        CrashSeverity.HIGH -> StatusWarning
                        CrashSeverity.MEDIUM -> MaterialTheme.colorScheme.secondary
                        CrashSeverity.INFO -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = sevColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "[${diag.severity.label}] ${diag.issueTitle}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = sevColor
                            )
                            Text(
                                text = diag.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            diag.recommendations.forEach { rec ->
                                Text(
                                    text = "• $rec",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (diag.quickAction != CrashQuickAction.NONE) {
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = {
                                        when (diag.quickAction) {
                                            CrashQuickAction.OPEN_JAVA_SETTINGS -> onNavigateToJavaSettings()
                                            CrashQuickAction.OPEN_PERFORMANCE -> onNavigateToPerformance()
                                            CrashQuickAction.OPEN_MODS -> onNavigateToMods()
                                            CrashQuickAction.NONE -> Unit
                                        }
                                    }
                                ) {
                                    Text(diag.quickAction.label)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Uygulama İçi Güncelleme Denetimi
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_update_card"),
                accentColor = MaterialTheme.colorScheme.primary,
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
                        Icon(imageVector = Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = stringResource(R.string.app_update_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Mevcut sürüm: v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::checkAppUpdate,
                        enabled = uiState.updateStatus !is AppUpdateStatus.Checking,
                        modifier = Modifier.testTag("check_app_update_button")
                    ) {
                        if (uiState.updateStatus is AppUpdateStatus.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Denetle")
                        }
                    }
                }

                when (val st = uiState.updateStatus) {
                    is AppUpdateStatus.UpToDate -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Riven Launcher güncel (v${st.currentVersion}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusSuccess
                            )
                        }
                    }
                    is AppUpdateStatus.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Yeni sürüm mevcut: v${st.latestVersion}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (st.changelog.isNotBlank()) {
                            Text(
                                text = st.changelog.take(280),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(st.releaseUrl)))
                                }
                            }
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sürüm Notlarını Tarayıcıda Aç")
                        }
                    }
                    is AppUpdateStatus.Error -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = st.message, style = MaterialTheme.typography.bodySmall, color = StatusError)
                    }
                    else -> Unit
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}
