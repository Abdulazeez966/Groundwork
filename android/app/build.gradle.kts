plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rheo.groundwork"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rheo.groundwork"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    // A fixed debug key kept in the project, so each new APK installs over the last one
    // (GitHub would otherwise make a new key every build and Android would refuse the update).
    // It is Android's standard throwaway debug key, not a secret. Make a private key before any store release.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // The Groundwork screens come straight from the shared web/groundwork.html, so phone and laptop never drift apart.
    sourceSets {
        getByName("main") { assets.srcDirs("../../web") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
}
