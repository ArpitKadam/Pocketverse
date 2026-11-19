// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.compat

import com.pocketverse.engine.compat.api.WindowsShim
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WindowsShimTest {
    @Test
    fun envPointsAppDataAndTempIntoTheUserDataFolder() {
        val env = WindowsShim.env("/data/game/UserData/")
        assertEquals("/data/game/UserData/AppData", env["APPDATA"])
        assertEquals("/data/game/UserData/Temp", env["TEMP"])
        assertEquals("/data/game/UserData/Temp", env["TMP"])
        assertEquals(WindowsShim.MACHINE_NAME, env["USERNAME"])
        assertEquals(WindowsShim.MACHINE_NAME, env["COMPUTERNAME"])
        assertEquals(WindowsShim.MACHINE_NAME, env["USERDOMAIN"])
    }

    @Test
    fun preludeAssignsEveryEntryAsASingleQuotedRubyString() {
        val prelude = WindowsShim.rubyPrelude(linkedMapOf("USERNAME" to "Pocketverse", "APPDATA" to "/d/it's/#{x}\\y"))
        val lines = prelude.lines().filter { it.startsWith("ENV[") }
        assertEquals("ENV['USERNAME'] = 'Pocketverse'", lines[0])
        // The quote and the backslash are escaped and "#{x}" stays text because the literal is single-quoted.
        assertEquals("ENV['APPDATA'] = '/d/it\\'s/#{x}\\\\y'", lines[1])
    }

    @Test
    fun preloadScriptsKeepMkxpZsOrderWithWin32LastBecauseKgl2NeedsIt() {
        assertEquals(listOf("ruby_classic_wrap.rb", "mkxp_wrap.rb", "win32_wrap.rb"), WindowsShim.preloadScripts.map { it.substringAfterLast('/') })
        assertTrue(WindowsShim.preloadScripts.all { it.startsWith("scripts/preload/") })
    }
}
