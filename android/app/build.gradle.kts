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
        versionCode = 2
        versionName = "2.0"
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
