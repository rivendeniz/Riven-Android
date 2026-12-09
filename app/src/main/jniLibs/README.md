# Riven Launcher - PojavLauncher (GPL-3.0) jniLibs Yerleşim Yapısı

Bu klasör, **PojavLauncher** açık kaynak deposundan (GPL-3.0) derlenmiş önceden hazırlanmış (prebuilt) `.so` yerel kütüphanelerinin APK içine paketlenmesi içindir.

## Desteklenen ABI Klasörleri
- `arm64-v8a/` (**Birincil hedef** - modern Android 64-bit ARM cihazlar)
- `armeabi-v7a/` (32-bit ARM uyumluluğu)
- `x86_64/` (Android emülatör ve x86_64 Chromebook desteği)

## Her ABI Klasörüne Yerleştirilecek Pojav Modülleri
1. `libpojavexec.so` & `libpojavexec_awt.so` — PojavLauncher çekirdek JVM/pencere köprüsü
2. `libglfw.so` — PojavLauncher Android GLFW portu
3. `liblwjgl_opengl.so` — LWJGL3 Android OpenGL uyarlaması
4. `libopenal.so` — OpenAL-Soft Android OpenSLES/AAudio ses motoru
5. `libgl4es_114.so` — OpenGL ES 3.x → Masaüstü OpenGL uyumluluk shim'i (veya Zink / ANGLE backend'leri)

> **Not:** `libriven_pojav_bridge.so` modülü `app/src/main/cpp/CMakeLists.txt` tarafından otomatik derlenir ve `PojavNativeBridge` aracılığıyla bu kütüphanelere `dlopen` / `dlsym` ile bağlanır.

## GPL-3.0 Lisans Uyumu
`libpojavexec`, Android `glfw` portu, `lwjgl3` uyarlaması ve `GL4ES` bileşenleri **GPL-3.0 / LGPL** kapsamındadır. Riven Launcher bu `.so` modüllerini aynı süreçte bağladığı için uygulamanın kaynak kodu da **GPL-3.0 uyumlu** şekilde dağıtılmalıdır (ayrıntılar için kök dizindeki `LICENSE_GPL3_COMPLIANCE.md` dosyasına bakın).
