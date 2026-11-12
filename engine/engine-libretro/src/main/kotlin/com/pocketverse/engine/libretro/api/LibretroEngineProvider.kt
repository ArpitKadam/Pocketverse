// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.libretro.api

import android.content.Context
import com.pocketverse.core.model.api.EngineRef
import com.pocketverse.engine.api.api.EngineCapabilities
import com.pocketverse.engine.api.api.EngineProvider
import com.pocketverse.engine.api.api.EngineRuntime
import com.pocketverse.engine.libretro.LibretroCore
import com.pocketverse.engine.libretro.LibretroRuntime

/** Runs games in the libretro cores we ship (mGBA now; melonDS with P3-6). */
class LibretroEngineProvider(private val context: Context) : EngineProvider {
    override fun supports(engine: EngineRef): Boolean = LibretroCore.forEngine(engine.id) != null

    override fun capabilities(engine: EngineRef): EngineCapabilities =
        EngineCapabilities(saveStates = true, memoryCheats = true, dualScreen = core(engine).dualScreen)

    override fun create(engine: EngineRef): EngineRuntime = LibretroRuntime(context, core(engine))

    private fun core(engine: EngineRef): LibretroCore =
        requireNotNull(LibretroCore.forEngine(engine.id)) { "not a libretro engine: ${engine.id}" }
}
