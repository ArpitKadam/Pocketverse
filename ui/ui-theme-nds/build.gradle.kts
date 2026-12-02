// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
}

dependencies {
    // ThemeMode and the token types are what this module implements and hands out.
    api(project(":ui:ui-theme-api"))

    testImplementation(libs.junit4)
}
