// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.player.api

import com.pocketverse.engine.api.api.GamePaths
import java.io.File

/**
 * A place to keep one save state: the quick slot, numbered slots 1 to [COUNT], or the automatic resume state.
 * Names follow `docs/architecture/STORAGE.md`: `state/quick.state`, `state/slot1.state`, `autostate/auto.state`,
 * each with a `.png` thumbnail of the same base name.
 */
sealed class StateSlot(val id: String) {
    data object Quick : StateSlot("quick")

    data class Numbered(val number: Int) : StateSlot("slot$number") {
        init {
            require(number in 1..COUNT) { "slot must be 1..$COUNT" }
        }
    }

    data object Auto : StateSlot("auto")

    companion object {
        const val COUNT = 8
    }
}

/** What is stored in a slot. [savedAtMillis] is null for an empty slot. */
data class SlotInfo(val slot: StateSlot, val file: File, val thumbnail: File?, val savedAtMillis: Long?) {
    val isEmpty: Boolean get() = savedAtMillis == null
}

/** [numbered] is how many numbered slots the platform has: 7 for the GBA, 8 for the DS (`PHASE6_ANSWERS.md`). The quick slot is always separate. */
class StateSlots(private val paths: GamePaths, val numbered: Int = StateSlot.COUNT) {
    fun file(slot: StateSlot): File = File(if (slot == StateSlot.Auto) paths.autostate else paths.state, slot.id + ".state")

    private fun thumbnailFile(slot: StateSlot): File = File(file(slot).parentFile, slot.id + ".png")

    fun info(slot: StateSlot): SlotInfo {
        val f = file(slot)
        val saved = if (f.isFile && f.length() > 0) f.lastModified() else null
        val thumb = thumbnailFile(slot).takeIf { saved != null && it.isFile }
        return SlotInfo(slot, f, thumb, saved)
    }

    /** The slots the player picks from, in order: quick, then 1 to [numbered]. */
    fun list(): List<SlotInfo> = listOf(StateSlot.Quick).plus((1..numbered).map { StateSlot.Numbered(it) }).map(::info)

    fun delete(slot: StateSlot) {
        file(slot).delete()
        thumbnailFile(slot).delete()
    }
}
