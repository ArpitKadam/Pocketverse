// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

/** One cheat as the emulator core takes it: [text] is its canonical lines joined by `+` (GBA) or a space (DS). */
data class CoreCode(val cheatId: String, val text: String)

/** An enabled cheat that cannot be handed to the core, with a plain-language [reason] for the player. */
data class CoreSkip(val cheatId: String, val reason: String)

/**
 * What the applier gives the core for a list of cheats: [codes] in the order they must be added, and [skipped]
 * (the cores cannot run everything; `docs/architecture/CHEAT_ENGINE.md`, "Applying").
 */
data class CorePlan(val codes: List<CoreCode>, val skipped: List<CoreSkip>)
