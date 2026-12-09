# Riven Launcher

Riven Launcher, Android (API 26–35) için Kotlin, Jetpack Compose (Material 3), Hilt (DI) ve Clean Architecture (`data` / `domain` / `ui` / `di`) ilkeleriyle geliştirilmiş modern bir Minecraft: Java Edition başlatıcısıdır.

---

## Temel Özellikler

- **Tasarım Sistemi**: Derin siyah (`#0A0A0F`), neon cyan (`#00E5FF`), elektrik moru (`#B14EFF`) ve canlı ikincil neon vurgularla Glassmorphism arayüz, animasyonlu Riven logosu, shimmer yükleme iskeletleri ve Material You dinamik renk desteği.
- **Çoklu Hesap & Kimlik Doğrulama**:
  - Resmi Microsoft Identity Platform v1 Device Code Flow (`Xbox Live` → `XSTS` → `Minecraft Services`).
  - Offline hesap desteği (standart `OfflinePlayer:<name>` MD5 UUID algoritması).
  - AES-256-GCM donanım anahtarlı (`EncryptedSharedPreferences`) jeton, API anahtarı ve salted SHA-256 PIN saklama.
- **Otomatik Java Kurulumu & Runtime Yönetimi**:
  - Sürüm tabanlı JRE seçimi: MC `≤ 1.16` → Java 8, `1.17–1.20.4` → Java 17, `1.20.5+` (1.21.11 dahil) → Java 21, yeni/gelecek sürümler için Java 25.
  - ARM64 uyumlu JRE indirme, `tar.gz` açma (path traversal korumalı) ve cihaz RAM'ine göre otomatik G1GC / `-Xmx` ayarları.
- **Sürüm İndirme & PojavLauncher Native Çekirdek**:
  - Mojang `piston-meta` üzerinden Release/Snapshot/Alpha/Beta listeleme, SHA-1 doğrulamalı paralel dosya indirme ve canlı JVM log konsolu.
  - PojavLauncher açık kaynak native köprüsü (`arm64-v8a`, `armeabi-v7a`, `x86_64`), GLFW/LWJGL3/GL4ES/OpenAL uyumluluk ortamı ve özelleştirilebilir sanal kontroller.
- **Mod & Modpack Yönetimi**:
  - Modrinth v2 ve CurseForge Core v1 API aramaları (sayfa başına ~100 öğe ve alt kısımda düzenli sayfalama çubuğu).
  - Zorunlu bağımlılık çözümleme, çakışma/güncelleme kontrolü, `.mrpack` / CurseForge ZIP instance kurulumu ve Android SAF üzerinden yerel `.jar` yükleme.
- **Akıllı Performans Motoru**:
  - CPU/RAM/GPU donanım analizi, Pil Tasarrufu / Dengeli / Performans / Ultra profilleri ve otomatik `options.txt` yazımı + oyun içi FPS katmanı.
- **Genel İndirme Yöneticisi & Araçlar**:
  - 3 paralel indirmeli kalıcı Room kuyruğu, HTTP `Range` duraklat/devam, hız & ETA ölçümü, otomatik 3x retry, Android 14+ `dataSync` Foreground Service (`RivenDownloadService`) ve Wi-Fi koruyucu.
  - Çoklu dil (`TR` / `EN`), SAF `.zip` yedekleme & geri yükleme, PIN kilit ekranı, Crash Log Analizi, Sunucu Listesi (TCP ping + Hızlı Katılım) ve tarayıcı tabanlı sürüm güncelleme denetimi.

---

## Kurulum ve Derleme

### Ön Koşullar
- Android Studio Ladybug veya üzeri / JDK 17+
- Android SDK Platform 35, `minSdk = 26`, `targetSdk = 35`
- İsteğe bağlı: CurseForge API aramaları için uygulamanın **Ayarlar > CurseForge API Anahtarı** bölümünden anahtarınızı şifreli olarak girebilir veya AI Studio **Secrets** panelinden `CURSEFORGE_API_KEY` tanımlayabilirsiniz (`.env.example` dosyasını referans alın).

### Gradle Komutları

```bash
# Debug APK derleme
./gradlew assembleDebug

# JVM & Robolectric birim testlerini çalıştırma
./gradlew :app:testDebugUnitTest
```

### PojavLauncher Native `.so` Kütüphaneleri
`MinecraftLauncher` ve `PojavNativeBridge`, `app/src/main/jniLibs/<abi>/` altında derlenmiş PojavLauncher paylaşımlı kütüphanelerini (`libpojavexec.so`, `libgl4es_114.so`, `libglfw.so`, `libopenal.so`, `liblwjgl.so`) bekler. CMake köprüsü `app/src/main/cpp/CMakeLists.txt` içinde yapılandırılmıştır.

---

## Lisans Notları (GPL-3.0 Uyumu)

Riven Launcher, Minecraft: Java Edition'ı Android üzerinde çalıştırabilmek için açık kaynaklı **PojavLauncher** native çekirdek bileşenlerini ve ilgili uyumluluk kütüphanelerini kullanır:

- **PojavLauncher native köprüsü & GLFW Android portu** — GNU General Public License v3.0 (GPL-3.0)
- **GL4ES** (OpenGL 2.x/3.x → OpenGL ES 3.x uyumluluk katmanı) — MIT / GPL uyumlu
- **LWJGL3** (Android uyarlaması) — BSD-3-Clause
- **OpenAL Soft** — LGPL-2.0+

Bu bileşenleri içeren dağıtımlarda GPL-3.0 koşulları gereği ilgili native katman ve türev çalışmaların kaynak kodu erişilebilir tutulmalı ve lisans bildirimleri korunmalıdır. Uygulama içinden **Ayarlar > Açık Kaynak & GPL-3.0 Lisansı** ekranından tüm bileşen detaylarına ulaşabilirsiniz.
