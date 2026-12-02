// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
    id("pocketverse.compose")
}

android {
    testOptions {
        unitTests {
            // Robolectric runs the Compose UI tests on the JVM and needs the merged resources.
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    // The controller takes an EngineProvider and a launch request, and reports an EngineResult.
    api(project(":engine:engine-api"))
    implementation(project(":ui:ui-theme-api"))
    implementation(project(":core:core-common"))
    api(libs.kotlinx.coroutines.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
