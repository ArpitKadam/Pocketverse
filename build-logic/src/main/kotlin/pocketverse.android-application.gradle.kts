// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("com.android.application")
}

android {
    namespace = "com.pocketverse.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pocketverse.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    // LibretroDroid loads emulator cores by file path, so native libraries must be extracted at install time.
    packaging { jniLibs { useLegacyPackaging = true } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
