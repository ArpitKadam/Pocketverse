// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.script.api

/** Which script engine a cheat is for. RPG Maker XP, VX and VX Ace (mkxp-z) are one family; Ren'Py is the other. */
enum class ScriptEngine { RGSS, RENPY }

/**
 * What a cheat does. [wire] is its name in the command file. The meaning of the two arguments [ScriptCheat.a] and
 * [ScriptCheat.b] depends on the kind:
 *
 * | kind | a | b | once | freeze |
 * | --- | --- | --- | --- | --- |
 * | SWITCH | switch id | 1 or 0 | set it | set it again every poll |
 * | VARIABLE | variable id | integer | set it | set it again |
 * | GOLD | amount | - | add the amount | keep gold at least the amount |
 * | ITEM | item id | count | add the count | keep at least the count |
 * | HEAL | - | - | restore the party | restore it again |
 * | RUBY | Ruby code | - | run it | run it every poll |
 * | SET | variable name (dots allowed) | Python literal | set it | set it again |
 * | PYTHON | Python code | - | run it | run it every poll |
 */
enum class ScriptCheatKind(val wire: String, val engine: ScriptEngine) {
    SWITCH("switch", ScriptEngine.RGSS),
    VARIABLE("variable", ScriptEngine.RGSS),
    GOLD("gold", ScriptEngine.RGSS),
    ITEM("item", ScriptEngine.RGSS),
    HEAL("heal", ScriptEngine.RGSS),
    RUBY("ruby", ScriptEngine.RGSS),
    SET("set", ScriptEngine.RENPY),
    PYTHON("python", ScriptEngine.RENPY),
}

/** [ONCE] runs when the cheat is switched on; [FREEZE] keeps applying it while it is on. */
enum class ScriptCheatMode(val wire: String) { ONCE("once"), FREEZE("freeze") }

data class ScriptCheat(
    val id: String,
    val name: String,
    val kind: ScriptCheatKind,
    val mode: ScriptCheatMode = ScriptCheatMode.ONCE,
    val a: String = "",
    val b: String = "",
    val enabled: Boolean = false,
) {
    val engine: ScriptEngine get() = kind.engine
}

/** Checks a cheat's arguments before it is saved or sent to a game. Pure. */
object ScriptCheatCheck {
    private val NAME = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")
    private val INT = Regex("-?[0-9]{1,9}")

    /** A plain-language reason the cheat cannot run, or null when it is fine. */
    fun problem(c: ScriptCheat): String? = when (c.kind) {
        ScriptCheatKind.SWITCH -> positiveId(c.a, "switch") ?: if (c.b != "0" && c.b != "1") "The value must be on (1) or off (0)." else null
        ScriptCheatKind.VARIABLE -> positiveId(c.a, "variable") ?: if (!INT.matches(c.b)) "The value must be a whole number." else null
        ScriptCheatKind.GOLD -> if (!INT.matches(c.a) || c.a.toInt() <= 0) "The amount must be a whole number above zero." else null
        ScriptCheatKind.ITEM -> positiveId(c.a, "item") ?: if (!INT.matches(c.b) || c.b.toInt() <= 0) "The count must be a whole number above zero." else null
        ScriptCheatKind.HEAL -> null
        ScriptCheatKind.RUBY, ScriptCheatKind.PYTHON -> if (c.a.isBlank()) "The code is empty." else null
        ScriptCheatKind.SET -> when {
            !NAME.matches(c.a) -> "The variable name must be letters, digits and underscores, with dots for fields."
            c.b.isBlank() -> "The value is empty."
            else -> null
        }
    }

    private fun positiveId(text: String, what: String): String? =
        if (!INT.matches(text) || text.toInt() <= 0) "The $what number must be a whole number above zero." else null
}
