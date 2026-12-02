// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
}

android {
    sourceSets {
        // SDL's Java side (zlib licence), copied in by tools/mkxp-android/build.sh; not committed.
        getByName("main").java.srcDir("src/sdl/java")
    }
}

dependencies {
    api(project(":engine:engine-api"))
    implementation(project(":engine:engine-scripthost"))
    implementation(project(":engine:engine-compat"))
    implementation(project(":cheats:cheats-script"))

    testImplementation(libs.junit4)
}
