# Riven Amethyst Android - ProGuard Rules

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep JNI classes
-keep class org.lwjgl.** { *; }
-keep class org.libsdl.** { *; }
-keep class net.kdt.pojavlaunch.** { *; }

# Keep GSON serialized classes
-keep class com.riven.amethyst.data.entity.** { *; }
-keep class net.kdt.pojavlaunch.value.** { *; }
-keep class net.kdt.pojavlaunch.value.launcherprofiles.** { *; }

# Keep Room entities
-keep class com.riven.amethyst.data.entity.** {
    *;
}

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Keep annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep JavaScript interface
-keepclassmembers class com.riven.amethyst.RivenJsInterface {
    public *;
}

# Keep WebView JavaScript interface methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Application class
-keep class com.riven.amethyst.RivenApplication { *; }

# Keep Activities
-keep class com.riven.amethyst.MainActivity { *; }
-keep class com.riven.amethyst.GameActivity { *; }
-keep class com.riven.amethyst.SettingsActivity { *; }

# Keep Services
-keep class com.riven.amethyst.services.** { *; }

# Keep Parcelable implementations
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep Serializable
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    !private <fields>;
    !private <methods>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Kotlinx Serialization
-dontwarn kotlinx.serialization.**

# Room
-dontwarn androidx.room.**

# Coroutines
-dontwarn kotlinx.coroutines.**

# Bouncy Castle
-dontwarn org.bouncycastle.**

# Microsoft MSAL
-dontwarn com.microsoft.identity.client.**

# LWJGL
-dontwarn org.lwjgl.**
-dontwarn org.libsdl.**

# PoJavLauncher
-dontwarn net.kdt.pojavlaunch.**

# Gson
-keepattributes Signature
-keep class sun.misc.Unsafe { *; }
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# AndroidX
-dontwarn androidx.**

# Keep Minecraft profile classes
-keep class net.kdt.pojavlaunch.value.launcherprofiles.** { *; }

# Keep custom controls
-keep class net.kdt.pojavlaunch.customcontrols.** { *; }
-keep class com.riven.amethyst.customcontrols.** { *; }

# Keep lifecycle classes
-keep class net.kdt.pojavlaunch.lifecycle.** { *; }
-keep class com.riven.amethyst.lifecycle.** { *; }

# Keep utils
-keep class net.kdt.pojavlaunch.utils.** { *; }
-keep class com.riven.amethyst.utils.** { *; }

# Keep prefs
-keep class net.kdt.pojavlaunch.prefs.** { *; }
-keep class com.riven.amethyst.prefs.** { *; }

# Keep tasks
-keep class net.kdt.pojavlaunch.tasks.** { *; }
-keep class com.riven.amethyst.tasks.** { *; }

# Keep modloaders
-keep class net.kdt.pojavlaunch.modloaders.** { *; }
-keep class com.riven.amethyst.modloaders.** { *; }

# Keep contracts
-keep class net.kdt.pojavlaunch.contracts.** { *; }
-keep class com.riven.amethyst.contracts.** { *; }

# Keep extra
-keep class net.kdt.pojavlaunch.extra.** { *; }
-keep class com.riven.amethyst.extra.** { *; }

# Keep progresskeeper
-keep class net.kdt.pojavlaunch.progresskeeper.** { *; }
-keep class com.riven.amethyst.progresskeeper.** { *; }

# Keep memory
-keep class net.kdt.pojavlaunch.memory.** { *; }
-keep class com.riven.amethyst.memory.** { *; }

# Keep multirt
-keep class net.kdt.pojavlaunch.multirt.** { *; }
-keep class com.riven.amethyst.multirt.** { *; }

# Keep plugins
-keep class net.kdt.pojavlaunch.plugins.** { *; }
-keep class com.riven.amethyst.plugins.** { *; }

# Keep fragments
-keep class net.kdt.pojavlaunch.fragments.** { *; }
-keep class com.riven.amethyst.fragments.** { *; }