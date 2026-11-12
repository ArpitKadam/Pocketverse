// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class EngineLifecycleTest {
    private fun at(vararg path: EngineState) = EngineLifecycle().also { l -> path.forEach(l::move) }

    @Test
    fun `the normal life goes through`() {
        val l = at(EngineState.LOADED, EngineState.RUNNING, EngineState.PAUSED, EngineState.RUNNING, EngineState.STOPPED, EngineState.CLOSED)
        assertEquals(EngineState.CLOSED, l.state)
    }

    @Test
    fun `running before loading is refused with both states named`() {
        val e = assertThrows<IllegalStateException> { EngineLifecycle().move(EngineState.RUNNING) }
        assertTrue(e.message!!.contains("NEW") && e.message!!.contains("RUNNING"))
    }

    @Test
    fun `a stopped engine cannot run again, and a closed one cannot do anything`() {
        assertThrows<IllegalStateException> { at(EngineState.LOADED, EngineState.STOPPED).move(EngineState.RUNNING) }
        assertThrows<IllegalStateException> { at(EngineState.CLOSED).move(EngineState.CLOSED) }
    }

    @Test
    fun `close is allowed from every live state, so cleanup after a crash always works`() {
        listOf(
            arrayOf(),
            arrayOf(EngineState.LOADED),
            arrayOf(EngineState.LOADED, EngineState.RUNNING),
            arrayOf(EngineState.LOADED, EngineState.RUNNING, EngineState.PAUSED),
            arrayOf(EngineState.LOADED, EngineState.STOPPED),
        ).forEach { path -> at(*path).move(EngineState.CLOSED) }
    }

    @Test
    fun `isActive is true only while a game is open`() {
        assertFalse(EngineLifecycle().isActive)
        assertTrue(at(EngineState.LOADED, EngineState.RUNNING).isActive)
        assertFalse(at(EngineState.LOADED, EngineState.STOPPED).isActive)
    }
}
