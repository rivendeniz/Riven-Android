package com.example.ui.screens.settings

import android.os.Build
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.AppLocaleManager
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StatusSuccess
import kotlin.math.roundToInt

/**
 * Ayarlar ekranı: DataStore üzerinden kalıcı Tema (Material You), RAM, Dil (TR/EN),
 * PIN Güvenlik Kilidi, şifreli CurseForge API anahtarı ve araç ekranlarına erişim.
 */
@Composable
fun SettingsScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToAddAccount: () -> Unit,
    onNavigateToJavaSettings: () -> Unit,
    onNavigateToLicense: () -> Unit = {},
    onNavigateToPerformance: () -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onNavigateToServers: () -> Unit = {},
    onNavigateToTools: () -> Unit = {},
    onLanguageChanged: (String) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var curseForgeKeyInput by rememberSaveable { mutableStateOf(uiState.curseForgeApiKey) }
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.curseForgeApiKey) {
        if (curseForgeKeyInput.isBlank() && uiState.curseForgeApiKey.isNotBlank()) {
            curseForgeKeyInput = uiState.curseForgeApiKey
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (showPinDialog) {
        PinSetupDialog(
            isPinCurrentlyEnabled = uiState.isPinEnabled,
            onDismiss = { showPinDialog = false },
            onSavePin = { pin ->
                viewModel.setPinCode(pin)
                showPinDialog = false
            },
            onDisablePin = {
                viewModel.clearPinCode()
                showPinDialog = false
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .testTag("settings_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            // Hesap Yönetimi Kartı
            SettingsNavCard(
                title = uiState.activeAccount?.username ?: "Hesap Bağlı Değil",
                subtitle = if (uiState.activeAccount != null) {
                    "Profil, skin ve çoklu hesap yönetimi"
                } else {
                    "Microsoft veya çevrimdışı hesap ekle"
                },
                icon = Icons.Filled.AccountCircle,
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                testTag = "settings_account_card",
                onClick = {
                    if (uiState.activeAccount != null) onNavigateToProfile()
                    else onNavigateToAddAccount()
                }
            )

            // İndirme Yöneticisi Kartı
            SettingsNavCard(
                title = stringResource(R.string.downloads_title),
                subtitle = "Paralel kuyruk, hız/ETA, duraklat/devam ve Wi-Fi koruyucu",
                icon = Icons.Filled.CloudDownload,
                accentColor = NeonEmerald,
                secondaryColor = MaterialTheme.colorScheme.primary,
                testTag = "settings_downloads_card",
                onClick = onNavigateToDownloads
            )

            // Sunucular & Hızlı Katılım Kartı
            SettingsNavCard(
                title = stringResource(R.string.servers_title),
                subtitle = "TCP ping ölçümü ve tek tıkla sunucuya bağlan",
                icon = Icons.Filled.Dns,
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryColor = NeonEmerald,
                testTag = "settings_servers_card",
                onClick = onNavigateToServers
            )

            // Araçlar, Yedekleme, Crash Analizi & Güncelleme Kartı
            SettingsNavCard(
                title = "Araçlar, Yedekleme & Crash Analizi",
                subtitle = "ZIP yedekleme/geri yükleme, log teşhis ve sürüm denetimi",
                icon = Icons.Filled.BuildCircle,
                accentColor = NeonMagenta,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                testTag = "settings_tools_card",
                onClick = onNavigateToTools
            )

            // Java Ayarları ve Runtime Yöneticisi Kartı
            SettingsNavCard(
                title = "Java Ayarları",
                subtitle = "Java 8 / 17 / 21 / 25 kurulumu, -Xmx ve G1GC",
                icon = Icons.Filled.Terminal,
                accentColor = NeonAmber,
                secondaryColor = MaterialTheme.colorScheme.primary,
                testTag = "settings_java_card",
                onClick = onNavigateToJavaSettings
            )

            // Akıllı Performans Motoru Kartı
            SettingsNavCard(
                title = "Akıllı Performans Motoru",
                subtitle = "Donanım analizi, FPS profilleri ve otomatik options.txt",
                icon = Icons.Filled.Speed,
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryColor = NeonMagenta,
                testTag = "settings_performance_card",
                onClick = onNavigateToPerformance
            )

            // Çoklu Dil Seçimi (TR / EN / Sistem)
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_language_card"),
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryAccent = NeonEmerald,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VibrantIconBadge(
                        icon = Icons.Filled.Language,
                        accentColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = NeonEmerald
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.language_setting_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Arayüz dilini anlık olarak Türkçe veya English seçin",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AppLocaleManager.LANG_SYSTEM to stringResource(R.string.language_system),
                        AppLocaleManager.LANG_TR to stringResource(R.string.language_turkish),
                        AppLocaleManager.LANG_EN to stringResource(R.string.language_english)
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = prefs.appLanguage == code,
                            onClick = {
                                viewModel.setAppLanguage(code)
                                AppLocaleManager.applyLanguage(context, code)
                                onLanguageChanged(code)
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("lang_chip_$code")
                        )
                    }
                }
            }

            // PIN Kilit Ekranı Güvenlik Kartı
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_pin_card"),
                accentColor = NeonMagenta,
                secondaryAccent = MaterialTheme.colorScheme.secondary,
                contentPadding = PaddingValues(18.dp),
                onClick = { showPinDialog = true }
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
                        VibrantIconBadge(
                            icon = Icons.Filled.Lock,
                            accentColor = NeonMagenta,
                            secondaryColor = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.pin_lock_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.isPinEnabled) {
                                    "Açılış koruması aktif (4-6 haneli şifreli PIN)"
                                } else {
                                    "Başlatıcı açılışını PIN kodu ile koruyun"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = (if (uiState.isPinEnabled) StatusSuccess else MaterialTheme.colorScheme.surfaceVariant).copy(alpha = 0.18f),
                        border = BorderStroke(
                            1.dp,
                            (if (uiState.isPinEnabled) StatusSuccess else MaterialTheme.colorScheme.outlineVariant).copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = if (uiState.isPinEnabled) "Aktif" else "Kapalı",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isPinEnabled) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // CurseForge API Anahtarı Kartı
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_curseforge_card"),
                accentColor = MaterialTheme.colorScheme.secondary,
                contentPadding = PaddingValues(18.dp)
            ) {
                val isKeyConfigured = uiState.curseForgeApiKey.isNotBlank() || uiState.hasBuildConfigCurseForgeKey
                val statusLabel = when {
                    uiState.curseForgeApiKey.isNotBlank() -> "Şifreli Kayıt Aktif"
                    uiState.hasBuildConfigCurseForgeKey -> "Yapılandırma Aktif"
                    else -> "Ayarlı Değil"
                }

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
                        VibrantIconBadge(
                            icon = Icons.Filled.VpnKey,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            secondaryColor = NeonMagenta
                        )
                        Column {
                            Text(
                                text = "CurseForge API Anahtarı",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "CurseForge mod ve modpack araması için gereklidir (şifreli saklanır)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = (if (isKeyConfigured) StatusSuccess else MaterialTheme.colorScheme.surfaceVariant).copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            (if (isKeyConfigured) StatusSuccess else MaterialTheme.colorScheme.outlineVariant).copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isKeyConfigured) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = curseForgeKeyInput,
                    onValueChange = { curseForgeKeyInput = it },
                    label = { Text("x-api-key ($2a$10$...)") },
                    placeholder = { Text("CurseForge Core API anahtarınızı yapıştırın") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showApiKey) "Anahtarı Gizle" else "Anahtarı Göster"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_curseforge_key_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.saveCurseForgeApiKey(curseForgeKeyInput) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_save_curseforge_key_button")
                    ) {
                        Text("Anahtarı Kaydet")
                    }
                    OutlinedButton(
                        onClick = {
                            curseForgeKeyInput = ""
                            viewModel.clearCurseForgeApiKey()
                        },
                        enabled = uiState.curseForgeApiKey.isNotBlank() || curseForgeKeyInput.isNotBlank(),
                        modifier = Modifier.testTag("settings_clear_curseforge_key_button")
                    ) {
                        Text("Temizle")
                    }
                }
            }

            // Material You Dynamic Color Kartı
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VibrantIconBadge(
                            icon = Icons.Filled.Palette,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            secondaryColor = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Material You Dinamik Renk",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    "Android duvar kağıdı renklerini koyu temaya uygula"
                                } else {
                                    "Android 12+ gerektirir (Neon Riven teması aktif)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = prefs.dynamicColorEnabled,
                        onCheckedChange = viewModel::setDynamicColor,
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        modifier = Modifier.testTag("dynamic_color_switch")
                    )
                }
            }

            // RAM Tahsis Kartı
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VibrantIconBadge(
                            icon = Icons.Filled.Memory,
                            accentColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = NeonEmerald,
                            size = 38.dp,
                            iconSize = 20.dp
                        )
                        Text(
                            text = "JVM Bellek Tahsisi (RAM)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${prefs.allocatedRamMb} MB",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Slider(
                    value = prefs.allocatedRamMb.toFloat(),
                    onValueChange = { raw ->
                        val stepped = (raw / 256f).roundToInt() * 256
                        viewModel.setAllocatedRam(stepped)
                    },
                    valueRange = 1024f..8192f,
                    modifier = Modifier.testTag("ram_allocation_slider")
                )
                Text(
                    text = "Ayarlar DataStore üzerinde kalıcı olarak saklanır.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Açık Kaynak & GPL-3.0 Lisans Uyumu Kartı
            SettingsNavCard(
                title = "Açık Kaynak & GPL-3.0 Lisansı",
                subtitle = "PojavLauncher, GLFW, LWJGL3, GL4ES ve OpenAL uyumluluk bildirimleri",
                icon = Icons.Filled.Gavel,
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                testTag = "settings_license_card",
                onClick = onNavigateToLicense
            )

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

@Composable
private fun SettingsNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    secondaryColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        accentColor = accentColor,
        secondaryAccent = secondaryColor,
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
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
                VibrantIconBadge(
                    icon = icon,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = title,
                tint = accentColor
            )
        }
    }
}

@Composable
private fun PinSetupDialog(
    isPinCurrentlyEnabled: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit,
    onDisablePin: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.pin_lock_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Başlatıcıyı açarken sorulacak 4 ila 6 haneli sayısal PIN kodunu girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { candidate ->
                        if (candidate.length <= 6 && candidate.all { it.isDigit() }) {
                            pinInput = candidate
                        }
                    },
                    label = { Text("4-6 Haneli PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSavePin(pinInput) },
                enabled = pinInput.length in 4..6
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isPinCurrentlyEnabled) {
                    TextButton(onClick = onDisablePin) {
                        Text("Kilidi Kaldır", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
