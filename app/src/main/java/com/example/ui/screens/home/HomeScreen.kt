package com.example.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AccountType
import com.example.ui.components.AnimatedNeonRivenLogo
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.NeonGlowButton
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta

/**
 * Riven Launcher Ana Ekranı.
 * - Aktif hesap rozeti (Profil / Hesap Ekle geçişi)
 * - Son oynanan sürüm kartı (Glassmorphism)
 * - Büyük neon glow "OYNA" butonu
 * - Canlı hızlı erişim kartları (Sürümler, Modlar, Modpackler, İndirmeler, Sunucular, Performans, Araçlar)
 */
@Composable
fun HomeScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToAddAccount: () -> Unit,
    onNavigateToVersions: () -> Unit,
    onNavigateToMods: () -> Unit,
    onNavigateToModpacks: () -> Unit,
    onNavigateToLaunchConsole: (String) -> Unit = {},
    onNavigateToPerformance: () -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onNavigateToServers: () -> Unit = {},
    onNavigateToTools: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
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
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Üst Başlık & Aktif Hesap Çipi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedNeonRivenLogo(drawProgress = 1f, size = 40.dp)
                    Column {
                        Text(
                            text = "RIVEN",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Aktif Hesap / Hesap Ekle Çipi
                val activeAccount = uiState.activeAccount
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            if (activeAccount != null) onNavigateToProfile()
                            else onNavigateToAddAccount()
                        }
                        .testTag("home_account_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeAccount != null) {
                            AsyncImage(
                                model = activeAccount.resolveAvatarUrl(),
                                contentDescription = "Aktif oyuncu avatarı",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Text(
                                text = activeAccount.username,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = "Hesap Ekle",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Hesap Ekle",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Son Oynanan Sürüm Kartı (Glassmorphism)
            GlassmorphismCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("last_played_version_card"),
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryAccent = NeonMagenta,
                contentPadding = PaddingValues(20.dp),
                onClick = onNavigateToVersions
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SON OYNANAN SÜRÜM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = NeonMagenta.copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            NeonMagenta.copy(alpha = 0.55f)
                        )
                    ) {
                        Text(
                            text = uiState.preferences.selectedLoader,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Minecraft ${uiState.preferences.lastPlayedVersion}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (uiState.activeAccount != null) {
                        val modeLabel = if (uiState.activeAccount!!.type == AccountType.MICROSOFT) {
                            "Microsoft Doğrulanmış"
                        } else {
                            "Çevrimdışı Profil"
                        }
                        "Aktif Profil: ${uiState.activeAccount!!.username} • $modeLabel"
                    } else {
                        "Oynamaya başlamak için bir Microsoft veya çevrimdışı hesap ekleyin."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoPill(
                        icon = Icons.Filled.Memory,
                        label = "${uiState.preferences.allocatedRamMb} MB RAM"
                    )
                    InfoPill(
                        icon = Icons.Filled.VerifiedUser,
                        label = if (uiState.totalAccounts > 0) {
                            "${uiState.totalAccounts} Hesap Hazır"
                        } else {
                            "Hesap Yok"
                        }
                    )
                }
            }

            // Büyük Neon Glow OYNA Butonu
            NeonGlowButton(
                text = stringResource(R.string.play_action),
                icon = Icons.Filled.PlayArrow,
                onClick = {
                    viewModel.onPlayClicked(
                        onRequireAccount = onNavigateToAddAccount,
                        onRequireVersionDownload = onNavigateToVersions,
                        onReadyToLaunch = onNavigateToLaunchConsole
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp),
                testTag = "home_play_button"
            )

            // Hızlı Erişim Başlığı
            Text(
                text = stringResource(R.string.quick_access),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            // Hızlı Erişim Kartları (Canlı Neon Grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAccessGlassCard(
                    title = stringResource(R.string.nav_versions),
                    subtitle = "Vanilla, Fabric, Forge",
                    icon = Icons.Filled.Layers,
                    accentColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = NeonEmerald,
                    onClick = onNavigateToVersions,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_versions"
                )
                QuickAccessGlassCard(
                    title = stringResource(R.string.nav_mods),
                    subtitle = "Modrinth & CurseForge",
                    icon = Icons.Filled.Extension,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    secondaryColor = NeonMagenta,
                    onClick = onNavigateToMods,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_mods"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAccessGlassCard(
                    title = stringResource(R.string.nav_modpacks),
                    subtitle = "Hazır Paketler",
                    icon = Icons.Filled.Inventory2,
                    accentColor = NeonMagenta,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    onClick = onNavigateToModpacks,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_modpacks"
                )
                QuickAccessGlassCard(
                    title = "Profil & Hesap",
                    subtitle = if (uiState.activeAccount != null) "Skin ve Süreler" else "Giriş Yap",
                    icon = Icons.Filled.AccountCircle,
                    accentColor = NeonAmber,
                    secondaryColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (uiState.activeAccount != null) onNavigateToProfile()
                        else onNavigateToAddAccount()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_profile"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAccessGlassCard(
                    title = "İndirmeler",
                    subtitle = "Kuyruk, Hız & ETA",
                    icon = Icons.Filled.CloudDownload,
                    accentColor = NeonEmerald,
                    secondaryColor = MaterialTheme.colorScheme.primary,
                    onClick = onNavigateToDownloads,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_downloads"
                )
                QuickAccessGlassCard(
                    title = "Sunucular",
                    subtitle = "Ping & Hızlı Katılım",
                    icon = Icons.Filled.Dns,
                    accentColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = NeonEmerald,
                    onClick = onNavigateToServers,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_servers"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAccessGlassCard(
                    title = "Performans",
                    subtitle = "${uiState.preferences.performanceProfile} • FPS",
                    icon = Icons.Filled.Speed,
                    accentColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = NeonMagenta,
                    onClick = onNavigateToPerformance,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_performance"
                )
                QuickAccessGlassCard(
                    title = "Araçlar & Yedek",
                    subtitle = "ZIP, Crash & Güncelleme",
                    icon = Icons.Filled.BuildCircle,
                    accentColor = NeonMagenta,
                    secondaryColor = NeonAmber,
                    onClick = onNavigateToTools,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_card_tools"
                )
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
private fun InfoPill(
    icon: ImageVector,
    label: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickAccessGlassCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    GlassmorphismCard(
        modifier = modifier.testTag(testTag),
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
            VibrantIconBadge(
                icon = icon,
                contentDescription = title,
                accentColor = accentColor,
                secondaryColor = secondaryColor,
                size = 42.dp,
                iconSize = 22.dp
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
