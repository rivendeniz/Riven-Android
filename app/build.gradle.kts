plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.riven.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.riven.launcher"
        minSdk = 24
        targetSdk = 34
        versionCode = 20402
        versionName = "2.4.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources {
        // Büyük medya dosyaları sıkıştırılmasın (video akışı için)
        noCompress += listOf("mp4", "webm")
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.11.0")

    // PojavLauncher entegrasyonu (Android API 33+)
    implementation("com.github.cedwenn:pojavlauncher-api:1.4.5")
    implementation("com.github.cedwenn:pojavlauncher-lib:1.4.5")
}
