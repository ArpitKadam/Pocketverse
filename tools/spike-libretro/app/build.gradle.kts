// SPDX-License-Identifier: GPL-3.0-only
plugins {
    id("com.android.application")
}

android {
    namespace = "dev.pocketverse.spike"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.pocketverse.spike"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0"
        ndk { abiFilters += listOf("arm64-v8a") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // LibretroDroid dlopens the core by file path, so the .so files must be extracted to the native library dir.
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation("com.github.Swordfish90:LibretroDroid:0.14.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
}
