// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // LibretroDroid dlopens the core by file path, so the core must be extracted to disk. (The app sets the same.)
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    api(project(":engine:engine-api"))
    implementation(project(":core:core-common"))
    implementation(libs.libretrodroid)
    // LibretroDroid declares these only for runtime; we compile against them (LifecycleRegistry, Flow).
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit4)
    androidTestImplementation(project(":cheats:cheats-gba"))
    androidTestImplementation(project(":cheats:cheats-nds"))
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
