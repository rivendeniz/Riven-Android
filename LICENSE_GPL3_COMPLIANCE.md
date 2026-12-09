# Riven Launcher — GPL-3.0 Lisans Uyumu ve Açık Kaynak Bildirimi

Riven Launcher, gerçek Minecraft: Java Edition istemcisini Android üzerinde çalıştırmak için **PojavLauncher** açık kaynak native çekirdeğini ve uyumluluk katmanlarını kullanır.

## 1. Kullanılan Üçüncü Taraf Native Bileşenler ve Lisansları

| Bileşen | Açıklama | Lisans |
|---|---|---|
| **PojavLauncher Core (`libpojavexec.so`)** | Android JVM/pencere/JNI köprüsü | **GPL-3.0** |
| **GLFW Android Port (`libglfw.so`)** | PojavLauncher dokunmatik/klavye/pencere portu | **Zlib + Pojav GPL-3.0 uyarlaması** |
| **LWJGL3 Android Uyarlaması (`liblwjgl_opengl.so`)** | LWJGL3 OpenGL/GLFW bağlayıcısı | **BSD-3-Clause + Pojav GPL-3.0 yamaları** |
| **GL4ES (`libgl4es_114.so`)** | OpenGL ES 3.x → Masaüstü GL uyumluluk shim'i | **MIT** |
| **OpenAL-Soft (`libopenal.so`)** | OpenSLES / AAudio 3B ses motoru | **LGPL-2.0+** |
| **Adoptium / OpenJDK JRE** | Android ARM64 Java Çalışma Zamanı | **GPL-2.0 with Classpath Exception** |

## 2. GPL-3.0 Uyum Stratejisi (Copyleft Gereksinimleri)

GNU General Public License v3.0 (GPL-3.0), güçlü bir **copyleft** lisansıdır:

1. **Aynı Süreç İçinde Bağlama (Direct JNI / `dlopen`):**
   - Riven Launcher, `libpojavexec.so`, Android `glfw` portu ve `lwjgl3` uyarlamasını doğrudan uygulama süreci içinde `PojavNativeBridge` üzerinden yüklediği için **GPL-3.0 Madde 5/6** uyarınca birleşik yazılım bütünü GPL-3.0 şartlarına tabidir.
   - Bu nedenle Riven Launcher'ın **tam kaynak kodu**, `CMakeLists.txt` derleme betikleri, JNI köprüleri ve lisans bildirimleri **GPL-3.0 uyumlu lisans** altında kullanıcıya sunulmalı; uygulama içinde açık kaynak bildirimi görünür olmalıdır.
2. **Alternatif İzolasyon Modeli (Ayrı Process / Plugin APK):**
   - Eğer başlatıcı arayüzü tescilli (proprietary) tutulmak istenirse, GPL-3.0 çekirdeği **ayrı bir GPL-3.0 lisanslı uygulama / servis süreci (separate APK + Binder/Socket IPC)** içine izole edilmelidir; yalnızca aynı süreç içinde `dlopen` yerine ayrı süreç sınırı (process isolation) GPL kapsamını ayırabilir.
3. **Kullanıcı Hakları:**
   - Kullanıcılar kaynak kodu inceleme, değiştirme ve PojavLauncher / GL4ES / OpenAL kütüphanelerini yeniden derleyip değiştirme hakkına sahiptir.
