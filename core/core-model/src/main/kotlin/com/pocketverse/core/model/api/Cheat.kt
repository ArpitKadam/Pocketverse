// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.core.model.api

/**
 * Code family of a cartridge cheat. Which GBA family a 16-digit line belongs to cannot always be told from the text
 * (see `docs/research/CHEAT_FORMATS.md` section 6), so the choice is stored with the cheat and the user can override it.
 */
enum class CodeFormat(val id: String) {
    /** Not decided yet: detected from the first lines when the cheat is applied. */
    AUTO("auto"),
    GBA_RAW_VBA("gba-raw"),
    GBA_GAMESHARK_V1("gba-gameshark-v1"),
    GBA_GAMESHARK_V1_RAW("gba-gameshark-v1-raw"),
    GBA_PAR_V3("gba-par-v3"),
    GBA_PAR_V3_RAW("gba-par-v3-raw"),

    /** Plain and encrypted Code Breaker: encryption starts at a `9xxxxxxx` line, so it is a property of the lines. */
    GBA_CODEBREAKER("gba-codebreaker"),
    NDS_ACTION_REPLAY("nds-action-replay");

    companion object {
        fun fromId(id: String): CodeFormat? = entries.firstOrNull { it.id == id }
    }
}

enum class CheatOriginKind(val id: String) {
    USER("user"),
    IMPORTED("imported");

    companion object {
        fun fromId(id: String): CheatOriginKind? = entries.firstOrNull { it.id == id }
    }
}

/** Where a cheat came from. [file] and [importer] are set for [CheatOriginKind.IMPORTED]. */
data class CheatOrigin(
    val kind: CheatOriginKind,
    val file: String? = null,
    val importer: String? = null,
) {
    companion object {
        val USER_ENTERED = CheatOrigin(CheatOriginKind.USER)
    }
}

/**
 * Which build of a game a cheat was written for. Codes carry absolute addresses, so they only fit one ROM revision.
 * GBA: the four letter game code from the ROM header; NDS: game code plus the header checksum used by R4 databases.
 */
data class GameKey(val gameCode: String, val checksum: String? = null)

/**
 * One cheat as the user sees it. [rawLines] is the source of truth, exactly the code lines the user typed or imported
 * (canonical spacing and upper case, nothing decoded). Decoded operations are derived from it by the cheat modules
 * and never stored.
 */
data class CheatEntry(
    val id: String,
    val name: String,
    val platform: Platform,
    val format: CodeFormat = CodeFormat.AUTO,
    val rawLines: List<String>,
    val enabled: Boolean = false,
    val notes: String = "",
    val origin: CheatOrigin = CheatOrigin.USER_ENTERED,
    /** Group shown in the cheat list (a database category). Null means top level. */
    val folder: String? = null,
    val gameKey: GameKey? = null,
) {
    init {
        require(platform.isCartridge) { "Cartridge cheats only; ${platform.id} games get engine-native cheats" }
        require(rawLines.isNotEmpty()) { "A cheat needs at least one code line" }
    }
}
