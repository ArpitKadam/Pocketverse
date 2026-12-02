// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.android-library")
}

android {
    sourceSets {
        // The official Ren'Py Android glue (SDL's activity, PythonSDLActivity) and its resources, copied in by
        // tools/renpy-android/harvest.py; not committed.
        getByName("main").java.srcDir("src/renpy/java")
        getByName("main").res.srcDir("src/renpy/res")
    }
    // The engine unpacks and loads its native library by path.
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    api(project(":engine:engine-api"))
    implementation(project(":cheats:cheats-script"))
    implementation(project(":engine:engine-scripthost"))
    // RenPyFileProvider (part of the official glue) extends FileProvider.
    implementation(libs.androidx.core)

    testImplementation(libs.junit4)
}
