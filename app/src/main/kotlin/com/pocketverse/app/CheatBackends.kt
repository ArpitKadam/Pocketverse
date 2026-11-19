// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.app

import com.pocketverse.cheats.core.api.CorePlan
import com.pocketverse.cheats.gba.api.GbaCorePlanner
import com.pocketverse.cheats.gba.api.GbaFormatDetector
import com.pocketverse.cheats.nds.api.NdsCorePlanner
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.Platform
import com.pocketverse.feature.cheats.api.CheatBackend

/** The cheat screen's view of the GBA decoders. */
internal object GbaCheatBackend : CheatBackend {
    override val platform = Platform.GBA
    override val formats = listOf(
        CodeFormat.GBA_RAW_VBA,
        CodeFormat.GBA_GAMESHARK_V1,
        CodeFormat.GBA_GAMESHARK_V1_RAW,
        CodeFormat.GBA_PAR_V3,
        CodeFormat.GBA_PAR_V3_RAW,
        CodeFormat.GBA_CODEBREAKER,
    )

    override fun detect(lines: List<String>): CodeFormat? = GbaFormatDetector.detect(lines).format
    override fun check(cheat: CheatEntry): String? = GbaCorePlanner.check(cheat)
    override fun plan(cheats: List<CheatEntry>): CorePlan = GbaCorePlanner.plan(cheats)
}

/** The cheat screen's view of the DS decoder: one code type, so no choice to offer. */
internal object NdsCheatBackend : CheatBackend {
    override val platform = Platform.NDS
    override val formats = emptyList<CodeFormat>()

    override fun detect(lines: List<String>): CodeFormat = CodeFormat.NDS_ACTION_REPLAY
    override fun check(cheat: CheatEntry): String? = NdsCorePlanner.check(cheat)
    override fun plan(cheats: List<CheatEntry>): CorePlan = NdsCorePlanner.plan(cheats)
}

internal fun cheatBackendFor(platform: Platform): CheatBackend? = when (platform) {
    Platform.GBA -> GbaCheatBackend
    Platform.NDS -> NdsCheatBackend
    else -> null
}
