// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.cheats.api

import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform

/**
 * What the cheat screen needs from one platform's decoders. Implemented by the app over `cheats-gba` and `cheats-nds`
 * (features may not depend on those modules).
 */
interface CheatBackend {
    val platform: Platform

    /** The code types the player may pick for a cheat; empty when the platform has only one. */
    val formats: List<CodeFormat>

    /** The type the lines most likely are, or null when it cannot be told. */
    fun detect(lines: List<String>): CodeFormat?

    /** Why [cheat] does not decode, in plain language; null when it decodes cleanly. */
    fun check(cheat: CheatEntry): String?

    /** The strings to give the core for the enabled cheats, and the enabled ones it cannot run. */
    fun plan(cheats: List<CheatEntry>): CorePlan
}
