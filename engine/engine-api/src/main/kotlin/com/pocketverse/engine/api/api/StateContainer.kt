// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.engine.api.api

import com.pocketverse.core.common.api.AtomicFiles
import java.io.ByteArrayOutputStream
import java.io.File

/** Who a save state belongs to. A state is only loaded into the same game, in an engine that can read it. */
data class StateHeader(
    /** `EngineRef.id`, for example `libretro-mgba`. */
    val engineId: String,
    /** Names the engine build that wrote the payload, for example `mgba-662dada`. Changes when states stop being compatible. */
    val engineTag: String,
    /** SHA-256 of the game (`GameRecord.hash.sha256`, 64 hex characters). */
    val contentSha256: String,
) {
    init {
        require(engineId.length in 1..255 && engineTag.length in 1..255) { "engine id and tag must be 1..255 characters" }
        require(contentSha256.length == 64 && contentSha256.all { it in '0'..'9' || it in 'a'..'f' }) { "contentSha256 must be 64 lowercase hex characters" }
    }
}

sealed interface StateRead {
    /** The state is for this game and engine. The engine's own data starts at [payloadOffset]. */
    data class Ok(val payloadOffset: Int) : StateRead

    /** [message] is plain language for the user. */
    data class Rejected(val message: String) : StateRead
}

/**
 * The file layout of every save state (`docs/architecture/STORAGE.md`): a small Pocketverse header, then whatever the
 * engine produced. The header lets a state from another game or an incompatible engine build be refused with a clear
 * message instead of being fed to the emulator.
 *
 * ```
 * "PVST" | format u8 (=1) | engineId len u8, bytes | engineTag len u8, bytes | sha256 32 bytes | payload...
 * ```
 */
object StateContainer {
    private val MAGIC = byteArrayOf('P'.code.toByte(), 'V'.code.toByte(), 'S'.code.toByte(), 'T'.code.toByte())
    private const val FORMAT = 1

    fun encode(header: StateHeader, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(payload.size + 96)
        out.write(MAGIC)
        out.write(FORMAT)
        header.engineId.toByteArray(Charsets.UTF_8).let { out.write(it.size); out.write(it) }
        header.engineTag.toByteArray(Charsets.UTF_8).let { out.write(it.size); out.write(it) }
        out.write(hexToBytes(header.contentSha256))
        out.write(payload)
        return out.toByteArray()
    }

    /** Writes the state atomically: a crash leaves the old state or the new one, never half of one. */
    fun write(target: File, header: StateHeader, payload: ByteArray) {
        target.parentFile?.mkdirs()
        AtomicFiles.write(target, encode(header, payload))
    }

    fun check(bytes: ByteArray, expected: StateHeader): StateRead {
        var pos = 0
        fun byte(): Int = if (pos < bytes.size) bytes[pos++].toInt() and 0xFF else -1
        fun text(): String? {
            val len = byte()
            if (len < 0 || pos + len > bytes.size) return null
            return String(bytes, pos, len, Charsets.UTF_8).also { pos += len }
        }
        if (bytes.size < MAGIC.size + 1 || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) return NOT_A_STATE
        pos = MAGIC.size
        if (byte() != FORMAT) return Rejected("This state was saved by a newer version of the app.")
        val engineId = text() ?: return NOT_A_STATE
        val engineTag = text() ?: return NOT_A_STATE
        if (pos + 32 > bytes.size) return NOT_A_STATE
        val sha = bytesToHex(bytes, pos, 32)
        pos += 32
        return when {
            sha != expected.contentSha256 -> Rejected("This state belongs to a different game.")
            engineId != expected.engineId -> Rejected("This state was saved with a different emulator.")
            engineTag != expected.engineTag -> Rejected("This state was saved with an older emulator version and can no longer be loaded.")
            else -> StateRead.Ok(pos)
        }
    }

    private val NOT_A_STATE = Rejected("This file is not a save state.")

    private fun Rejected(message: String) = StateRead.Rejected(message)

    private fun hexToBytes(hex: String): ByteArray = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun bytesToHex(b: ByteArray, from: Int, count: Int): String {
        val sb = StringBuilder(count * 2)
        for (i in from until from + count) sb.append("0123456789abcdef"[(b[i].toInt() shr 4) and 0xF]).append("0123456789abcdef"[b[i].toInt() and 0xF])
        return sb.toString()
    }
}
