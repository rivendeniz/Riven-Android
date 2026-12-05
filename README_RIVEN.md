# Riven Launcher — Android (Amethyst motoru + Riven arayüzü)

Bu proje iki parçanın birleşimidir:
- **Motor:** `Amethyst-Android` (Minecraft başlatma, Java çalışma zamanı, MobileGlues/Zink/gl4es çizicileri, Fabric/Forge/NeoForge, Modrinth/CurseForge modpack içe aktarma)
- **Arayüz:** Riven Launcher'ın web arayüzü (`app_pojavlauncher/src/main/assets/riven_web`), Android'de tam ekran WebView olarak çalışır.

Arayüz `fetch('/api/...)` çağrılarını `RivenNative` JavaScript köprüsüne yönlendirir (`riven/RivenApi.java`), o da Amethyst sınıflarını çağırır. Yani C# sunucu gerekmez.

## Yenilikler
- **Hesap:** Microsoft girişi (Amethyst'in giriş ekranı) **ve** çevrimdışı/cracked giriş. Riven'deki "yerel hesabı engelle" kısıtı ve Amethyst'in "önce Microsoft hesabı gerekir" kontrolü kaldırıldı. Çevrimdışı hesap premium sunuculara giremez.
- **Otomatik FPS ayarı** (`riven/RivenTuner.java`): RAM, işlemci (büyük çekirdek/GHz), GPU (Adreno/Mali/Xclipse/PowerVR), ekran çözünürlüğü, yenileme hızı, Vulkan ve Android sürümünü okur; LOW/MID/HIGH/ULTRA sınıfı çıkarır. Her oyun başlangıcında şunları ayarlar: Java RAM, çözünürlük oranı, sürekli performans, büyük çekirdek ataması, çizici (≤1.16 için gl4es, yenilerde MobileGlues), `options.txt` (render/simülasyon mesafesi, parçacık, gölge, FPS sınırı = ekran Hz). Hesap sayfasında mod seçilebilir: Otomatik / Maksimum FPS / Dengeli / Kalite.
- **FPS BOOST:** Cihaza uygun Fabric FPS modlarını (Lithium, FerriteCore, ModernFix, Entity Culling, ImmediatelyFast…, güçlü cihazda Sodium) Modrinth'ten kurar.
- Mod / resource pack / shader arama ve kurma (Modrinth), dünya listesi, instance yönetimi.
- Forge/NeoForge/Quilt, `.jar` mod yükleyici, modpack içe aktarma, kontrol düzeni: Hesap sayfasındaki "Gelişmiş" düğmeleriyle Amethyst ekranları açılır; oluşan profiller Riven listesinde görünür.

## Derleme
Depodaki zip'lerde git submodule'leri (SDL, sdl2-compat, MioLibPatcher, androidnsbypass) ve Java 8 çalışma zamanı **yoktu**. İki yol:
1. **GitHub Actions (önerilen):** Projeyi GitHub'a yükle → Actions → "Riven Android APK" → Run workflow. APK, çıktılarda `Riven-Android-debug` olarak çıkar.
2. **Yerel:** `powershell -ExecutionPolicy Bypass -File prepare-dependencies.ps1`, JRE8 varlıklarını `app_pojavlauncher/src/main/assets/components/jre` içine koy, JDK 8 + 21, Android SDK 36.1/37, NDK 27.3.13750724 ve 28.2.13676358, CMake 3.22.1, Gradle 9.6.1 ile `:app_pojavlauncher:assembleDebug`.

## Dürüst notlar
- Bu kod yazıldığı ortamda **derlenip telefonda denenmedi** (Android SDK/ağ yoktu). Kullanılan Amethyst API'leri kaynaktan tek tek doğrulandı ama ilk derlemede küçük hata çıkabilir; çıkarsa hata metnini gönder, düzelteyim.
- Henüz yok: CurseForge, skin kütüphanesi, Discord, sunucu listesi düzenleme, özel instance simgesi, Riven oyun içi tema paketi/RivenTag modu (varlıklar `assets/riven_pack` ve `riventag-1.21.11.jar` olarak duruyor, bağlanmadı).
- Lisans: Amethyst LGPL-3.0, MobileGlues LGPL-2.1 (`LICENSE`, `assets/licenses`).
