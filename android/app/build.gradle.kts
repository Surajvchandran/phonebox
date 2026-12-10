plugins {
    id("com.android.application")
}

android {
    namespace = "com.phonebox.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.phonebox.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 3
        versionName = "2.1"
    }
    // One fixed key (the standard Android debug one), so every build, on your PC or on GitHub, is signed
    // the same way and a new version installs over the old one without uninstalling.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
// No library dependencies on purpose: nothing extra to download.
