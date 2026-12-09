package com.example.ui.screens.accounts

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AccountType
import com.example.domain.model.MicrosoftAuthProgress
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.NeonGlowButton
import kotlinx.coroutines.launch

/**
 * Microsoft OAuth2 (Device Code Flow) ve Çevrimdışı (OfflinePlayer MD5 UUID)
 * hesap ekleme ekranı.
 */
@Composable
fun AddAccountScreen(
    onBack: () -> Unit,
    onAccountAdded: () -> Unit,
    viewModel: AddAccountViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.createdAccount) {
        if (uiState.createdAccount != null) {
            onAccountAdded()
        }
    }

    if (uiState.showOfflineLegalDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissOfflineLegalDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            icon = {
                Icon(
                    imageVector = Icons.Filled.GppMaybe,
                    contentDescription = "Yasal Uyarı",
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = {
                Text(
                    text = "Çevrimdışı Mod Yasal Uyarısı",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Çevrimdışı (Offline) hesaplar yalnızca yerel ağ, tek oyunculu veya kimlik doğrulaması kapalı (online-mode=false) özel sunucularda kullanım içindir.\n\n" +
                        "Resmi Mojang/Microsoft sunucularına bağlanmak için lisanslı bir Microsoft hesabı ile giriş yapmanız gerekir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmAddOfflineAccount,
                    modifier = Modifier.testTag("offline_legal_confirm_button")
                ) {
                    Text("Anladım, Oluştur")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissOfflineLegalDialog,
                    modifier = Modifier.testTag("offline_legal_cancel_button")
                ) {
                    Text("İptal")
                }
            }
        )
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Üst Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("add_account_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Hesap Ekle",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Microsoft OAuth2 veya Çevrimdışı Profil",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mod Seçici (Microsoft / Offline)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.selectedMode == AccountType.MICROSOFT,
                    onClick = { viewModel.selectMode(AccountType.MICROSOFT) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Window,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("mode_tab_microsoft")
                ) {
                    Text("Microsoft")
                }
                SegmentedButton(
                    selected = uiState.selectedMode == AccountType.OFFLINE,
                    onClick = { viewModel.selectMode(AccountType.OFFLINE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("mode_tab_offline")
                ) {
                    Text("Çevrimdışı")
                }
            }

            // Hata Mesajı Kartı
            AnimatedVisibility(visible = uiState.errorMessage != null) {
                GlassmorphismCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = MaterialTheme.colorScheme.error,
                    secondaryAccent = MaterialTheme.colorScheme.error,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (uiState.selectedMode == AccountType.MICROSOFT) {
                MicrosoftAuthSection(
                    uiState = uiState,
                    onStartLogin = viewModel::startMicrosoftLogin,
                    onCancelLogin = viewModel::cancelMicrosoftLogin,
                    onCopyCode = { code ->
                        clipboard.setText(AnnotatedString(code))
                        scope.launch { snackbarHostState.showSnackbar("Kod panoya kopyalandı: $code") }
                    },
                    onOpenBrowser = { uri ->
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                        context.startActivity(intent)
                    }
                )
            } else {
                OfflineAuthSection(
                    uiState = uiState,
                    onUsernameChanged = viewModel::onOfflineUsernameChanged,
                    onCreateClicked = viewModel::requestOfflineLegalConfirmation
                )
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
private fun MicrosoftAuthSection(
    uiState: AddAccountUiState,
    onStartLogin: () -> Unit,
    onCancelLogin: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Microsoft v1 Device Code Akışı",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Azure uygulaması gerektirmeden resmi Live v1 akış kodu (login.live.com) üzerinden Xbox Live → XSTS → Minecraft Services oturumu açılır. Jetonlar AES-256-GCM ile şifreli saklanır.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (val progress = uiState.msAuthProgress) {
            null, is MicrosoftAuthProgress.Error -> {
                NeonGlowButton(
                    text = "MICROSOFT İLE GİRİŞ YAP",
                    icon = Icons.Filled.Window,
                    onClick = onStartLogin,
                    enabled = !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_ms_login_button"
                )
            }

            is MicrosoftAuthProgress.WaitingForUser -> {
                val session = progress.session
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "TARAYICI DOĞRULAMA KODU",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = session.userCode,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 4.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = session.verificationUri,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyCode(session.userCode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_device_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kopyala")
                        }
                        Button(
                            onClick = { onOpenBrowser(session.verificationUri) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_ms_verification_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tarayıcı Aç")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Kullanıcı onayı bekleniyor...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onCancelLogin,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("İptal Et")
                    }
                }
            }

            else -> {
                val stepLabel = when (progress) {
                    MicrosoftAuthProgress.RequestingCode -> "Device code alınıyor..."
                    MicrosoftAuthProgress.ExchangingXboxLive -> "Xbox Live kimlik doğrulaması..."
                    MicrosoftAuthProgress.ExchangingXsts -> "XSTS yetkilendirmesi alınıyor..."
                    MicrosoftAuthProgress.LoggingIntoMinecraft -> "Minecraft Services oturumu açılıyor..."
                    MicrosoftAuthProgress.CheckingEntitlement -> "Minecraft: Java Edition lisansı doğrulanıyor..."
                    MicrosoftAuthProgress.FetchingProfile -> "Oyuncu profili ve skin yükleniyor..."
                    is MicrosoftAuthProgress.Completed -> "Tamamlandı!"
                    is MicrosoftAuthProgress.WaitingForUser,
                    is MicrosoftAuthProgress.Error -> "İşleniyor..."
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineAuthSection(
    uiState: AddAccountUiState,
    onUsernameChanged: (String) -> Unit,
    onCreateClicked: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = MaterialTheme.colorScheme.secondary,
        contentPadding = PaddingValues(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Çevrimdışı Hesap (Offline UUID)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Kullanıcı adınızdan deterministik MD5 algoritmasıyla (\"OfflinePlayer:<ad>\") otomatik UUID üretilir.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = uiState.offlineUsername,
            onValueChange = onUsernameChanged,
            label = { Text("Minecraft Kullanıcı Adı") },
            placeholder = { Text("Örn: RivenPlayer") },
            singleLine = true,
            isError = uiState.offlineUsername.isNotEmpty() && !uiState.isOfflineUsernameValid,
            supportingText = {
                Text("3-16 karakter: harf, rakam ve alt çizgi (_)")
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_username_input")
        )

        AnimatedVisibility(visible = uiState.offlineUuidPreview.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = "ÜRETİLEN OFFLINE UUID (MD5 v3)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = uiState.offlineUuidPreview,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        NeonGlowButton(
            text = "ÇEVRİMDIŞI HESAP EKLE",
            icon = Icons.Filled.PersonOutline,
            onClick = onCreateClicked,
            enabled = uiState.isOfflineUsernameValid && !uiState.isBusy,
            primaryColor = MaterialTheme.colorScheme.secondary,
            secondaryColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
            testTag = "create_offline_account_button"
        )
    }
}
