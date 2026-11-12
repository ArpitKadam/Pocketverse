// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.jvm-library")
}

dependencies {
    // GameRecord and EngineRef are part of this module's public API.
    api(project(":core:core-model"))
    implementation(project(":core:core-common"))
}
