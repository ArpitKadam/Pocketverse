// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
    id("pocketverse.compose")
}

android {
    testOptions {
        unitTests {
            // Robolectric runs the Compose test on the JVM and needs the merged resources.
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    // UiMode and Platform are part of this module's public API.
    api(project(":core:core-model"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
