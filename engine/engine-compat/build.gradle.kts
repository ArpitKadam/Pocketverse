// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.jvm-library")
}

dependencies {
    // JSON is part of the patch-list API; core-model exposes kotlinx.serialization.json as api.
    implementation(project(":core:core-model"))
}
