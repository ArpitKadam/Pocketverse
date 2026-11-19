// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.cheats.nds.api

import com.pocketverse.cheats.core.api.ImportResult
import com.pocketverse.cheats.core.api.TextIssue
import com.pocketverse.core.model.api.CheatEntry
import com.pocketverse.core.model.api.CheatOrigin
import com.pocketverse.core.model.api.CheatOriginKind
import com.pocketverse.core.model.api.CodeFormat
import com.pocketverse.core.model.api.GameKey
import com.pocketverse.core.model.api.Platform
import java.io.StringReader
import java.util.UUID
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/** One game of a `codelist` cheat database. */
data class XmlGame(val name: String, val gameCode: String, val checksum: String?, val folders: List<XmlFolder>)

data class XmlFolder(val name: String, val cheats: List<XmlCheat>)

data class XmlCheat(val name: String, val note: String, val codes: String)

class CodeListException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The XML cheat database melonDS-Android reads (`<codelist><game><folder><cheat>...`,
 * `docs/research/CHEAT_FORMATS.md` section 3.9). A database lists many games; [parse] returns all of them and
 * [toCheats] converts the one the player has. DOCTYPE and entity declarations are refused outright, so a hostile
 * file cannot make the parser read files or expand entities.
 */
object CodeListXml {
    private const val MAX_CHARS = 64 * 1024 * 1024

    fun parse(text: String): List<XmlGame> {
        if (text.length > MAX_CHARS) throw CodeListException("The file is too large")
        if (Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
            throw CodeListException("DOCTYPE and entity declarations are not accepted")
        }
        val factory = SAXParserFactory.newInstance()
        factory.isNamespaceAware = false
        for (feature in listOf("http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false)) {
            try { factory.setFeature(feature.first, feature.second) } catch (_: Exception) { /* the textual check above still holds */ }
        }
        val handler = Handler()
        try {
            factory.newSAXParser().parse(InputSource(StringReader(text)), handler)
        } catch (e: SAXException) {
            throw CodeListException("Not valid XML: ${e.message}", e)
        }
        if (!handler.sawRoot) throw CodeListException("The root element must be <codelist>")
        return handler.games
    }

    /** The games that match [key]: same game code, and same checksum when both sides have one. */
    fun select(games: List<XmlGame>, key: GameKey): List<XmlGame> = games.filter { g ->
        g.gameCode.equals(key.gameCode, ignoreCase = true) &&
            (key.checksum == null || g.checksum == null || g.checksum.equals(key.checksum, ignoreCase = true))
    }

    fun toCheats(game: XmlGame, fileName: String, newId: () -> String = { UUID.randomUUID().toString() }): ImportResult {
        val cheats = ArrayList<CheatEntry>()
        val issues = ArrayList<TextIssue>()
        val key = GameKey(game.gameCode, game.checksum)
        for (folder in game.folders) for (c in folder.cheats) {
            val digits = c.codes.filterNot { it.isWhitespace() }
            if (digits.isEmpty() || digits.length % 16 != 0 || !digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                issues += TextIssue(0, "\"${c.name}\": the code must be pairs of 8 hex digits; skipped", true)
                continue
            }
            cheats += CheatEntry(
                newId(), c.name.ifEmpty { "Cheat" }, Platform.NDS, CodeFormat.NDS_ACTION_REPLAY,
                digits.chunked(16).map { it.substring(0, 8).uppercase() + " " + it.substring(8).uppercase() },
                notes = c.note, origin = CheatOrigin(CheatOriginKind.IMPORTED, fileName, "melonds-xml"), folder = folder.name.ifEmpty { null }, gameKey = key,
            )
        }
        return ImportResult(cheats, issues)
    }

    private class Handler : DefaultHandler() {
        val games = ArrayList<XmlGame>()
        var sawRoot = false
        private val path = ArrayList<String>()
        private val text = StringBuilder()

        private var gameName = ""
        private var gameId = ""
        private var folders = ArrayList<XmlFolder>()
        private var folderName = ""
        private var cheats = ArrayList<XmlCheat>()
        private var cheatName = ""
        private var cheatNote = ""
        private var cheatCodes = ""

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes?) {
            if (path.isEmpty()) {
                if (qName != "codelist") throw SAXException("The root element must be <codelist>")
                sawRoot = true
            }
            path += qName
            text.setLength(0)
            when (qName) {
                "game" -> { gameName = ""; gameId = ""; folders = ArrayList() }
                "folder" -> { folderName = ""; cheats = ArrayList() }
                "cheat" -> { cheatName = ""; cheatNote = ""; cheatCodes = "" }
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (text.length < 1_000_000) text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            val value = text.toString().trim()
            val parent = path.getOrNull(path.size - 2)
            when (qName) {
                "name" -> when (parent) {
                    "game" -> gameName = value
                    "folder" -> folderName = value
                    "cheat" -> cheatName = value
                }
                "gameid" -> if (parent == "game") gameId = value
                "note" -> if (parent == "cheat") cheatNote = value
                "codes" -> if (parent == "cheat") cheatCodes = value
                "cheat" -> if (parent == "folder") cheats += XmlCheat(cheatName, cheatNote, cheatCodes)
                "folder" -> if (parent == "game" && cheats.isNotEmpty()) folders += XmlFolder(folderName, cheats)
                "game" -> if (parent == "codelist" && folders.isNotEmpty() && gameId.isNotEmpty()) {
                    val parts = gameId.split(' ').filter { it.isNotEmpty() }
                    games += XmlGame(gameName, parts[0], parts.getOrNull(1), folders)
                }
            }
            path.removeAt(path.lastIndex)
            text.setLength(0)
        }
    }
}
