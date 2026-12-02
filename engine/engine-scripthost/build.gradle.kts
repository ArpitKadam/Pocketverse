// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
}

dependencies {
    api(project(":engine:engine-api"))

    testImplementation(libs.junit4)
}
