# Riven Launcher — Android (yalnızca arayüz)

Masaüstü sürümündeki `web/` arayüzü birebir (değiştirilmeden) bir Android WebView içinde çalışır.
C# sunucusunun yerine `app/src/main/assets/android-shim.js` geçer: `/api/...` isteklerini telefonda karşılar
(instance'lar, hesap adı, tema, dil, arkadaşlar, skin kitaplığı localStorage'da tutulur; Keşfet sayfası Modrinth'ten canlı veri çeker).

Oyun başlatma, mod kurma, Microsoft girişi gibi masaüstüne özel işlemler yoktur; arayüz bunlar için kendi "mobil" kipine geçer.

## Derleme
- Android Studio: klasörü aç → Sync → Run (veya Build > Build APK).
- GitHub: repoya yükle → Actions > "Android APK" > Run workflow → `app-debug.apk` indir.
- Komut satırı: `gradle wrapper --gradle-version 8.7 && ./gradlew assembleDebug`
  (JDK 17 + Android SDK 34 gerekir). APK: `app/build/outputs/apk/debug/app-debug.apk`

Arayüzü güncellemek için `web/` içeriğini `app/src/main/assets/` altına kopyala; `index.html` içinde
`__RIVEN_TOKEN__` yerine `android` yaz ve `<script src="/android-shim.js">` satırını koru.
