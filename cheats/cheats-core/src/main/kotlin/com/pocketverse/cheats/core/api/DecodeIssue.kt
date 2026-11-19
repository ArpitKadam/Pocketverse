// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.core.api

/**
 * A line that could not be decoded; [line] is the 0-based index into the cheat's lines. [strict] marks lines the
 * reference emulator would accept (and then ignore or mis-run) that the decoder refuses on purpose.
 */
data class DecodeIssue(val line: Int, val message: String, val strict: Boolean = false)
