// SPDX-License-Identifier: GPL-3.0-only

plugins {
    id("pocketverse.jvm-library")
}

dependencies {
    api(project(":core:core-model"))
    api(project(":cheats:cheats-core"))
}
