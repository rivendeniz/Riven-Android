package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassmorphismCard

private data class NativeLicenseEntry(
    val component: String,
    val license: String,
    val role: String
)

/**
 * PojavLauncher GPL-3.0 lisans uyumu, OpenGL ES -> Masaüstü GL shim bildirimi ve
 * açık kaynak bileşen listesi ekranı.
 */
@Composable
fun PojavLicenseScreen(
    onBack: () -> Unit
) {
    val entries = listOf(
        NativeLicenseEntry(
            component = "PojavLauncher Çekirdeği (libpojavexec.so)",
            license = "GPL-3.0",
            role = "Android JVM pencere köprüsü, JNI olay yönlendirici ve Minecraft başlatma katmanı"
        ),
        NativeLicenseEntry(
            component = "GLFW Android Portu (libglfw.so)",
            license = "Zlib + GPL-3.0",
            role = "Dokunmatik/klavye/fare olaylarını GLFW3 arayüzüne çeviren Android portu"
        ),
        NativeLicenseEntry(
            component = "LWJGL3 Android Uyarlaması (liblwjgl_opengl.so)",
            license = "BSD-3 + GPL-3.0",
            role = "LWJGL3 OpenGL ve giriş çağrılarını Android yerel kütüphanelerine bağlar"
        ),
        NativeLicenseEntry(
            component = "GL4ES (libgl4es_114.so) / Zink / ANGLE",
            license = "MIT / Mesa",
            role = "OpenGL ES 3.x üzerinden masaüstü OpenGL uyumluluk shim katmanı"
        ),
        NativeLicenseEntry(
            component = "OpenAL-Soft (libopenal.so)",
            license = "LGPL-2.0+",
            role = "OpenSLES / AAudio tabanlı 3B oyun ses motoru"
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .widthIn(max = 720.dp)
            .testTag("pojav_license_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("license_back_button")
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
                    text = "GPL-3.0 Lisans Uyumu",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "PojavLauncher native çekirdeği ve açık kaynak bildirimleri",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        GlassmorphismCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "GPL-3.0 Copyleft Yükümlülükleri",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Riven Launcher, sıfırdan OpenGL köprüsü yazmak yerine PojavLauncher'ın GPL-3.0 lisanslı native çekirdeğini (GLFW, LWJGL3, GL4ES, OpenAL) kullanır.\n\n" +
                    "• Aynı süreçte bağlantı (JNI / dlopen): Bu kütüphaneler doğrudan uygulama sürecine bağlandığı için Riven Launcher kaynak kodunun tamamı GPL-3.0 uyumlu lisansla paylaşılmalıdır.\n" +
                    "• Ayrı süreç izolasyonu (Alternatif): Kaynak kapatılmak istenirse GPL-3.0 çekirdeği yalnızca ayrı bir APK/servis süreci (IPC) içinde izole edilerek dağıtılabilir.\n" +
                    "• Kullanıcılar CMakeLists.txt, JNI köprüleri ve native modülleri inceleme ve yeniden derleme hakkına sahiptir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        entries.forEach { entry ->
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = entry.component,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = entry.license,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.role,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
