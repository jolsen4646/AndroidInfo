package com.example.androidinfo.tests

/** One key that was pressed: Android's name for it, and the input device it came from. */
data class KeyPress(val name: String, val device: String)

/**
 * What the key and scanner test has received so far. A barcode scanner that types like a keyboard
 * sends one key per character and usually ends with Enter or Tab, so [lines] holds whole codes.
 *
 * Not all of them mark the end: the PAX A77 hands over each code as text for the text field, with nothing
 * after it (its scan button is key F8), so several codes ran together on one line. Therefore text that
 * arrives whole is a line of its own, and so is what is typed after a pause of [PAUSE_MS]; a scanner
 * types far faster than that. [typedAtMs] is when [typing] last grew, on any steady clock.
 */
data class KeyLog(
    val keys: List<KeyPress> = emptyList(),
    val lines: List<String> = emptyList(),
    val typing: String = "",
    val typedAtMs: Long = 0,
) {
    /** [character] is what the key types, or null for a key such as Volume up. */
    fun pressed(press: KeyPress, character: Char?, nowMs: Long): KeyLog {
        val log = copy(keys = (listOf(press) + keys).take(KEYS_SHOWN))
        return when {
            character == '\n' || character == '\r' || character == '\t' -> log.endLine()
            character == null || character < ' ' -> log
            else -> log.typed(character.toString(), nowMs)
        }
    }

    /** Text that arrived through the text field. A single character may be one of many; more than one is a whole code. */
    fun received(text: String, nowMs: Long): KeyLog = when {
        text.isEmpty() -> this
        text.length == 1 && text[0] >= ' ' -> typed(text, nowMs)
        else -> text.split('\r', '\n', '\t').fold(endLine()) { log, part -> log.copy(typing = part).endLine() }
    }

    private fun typed(text: String, nowMs: Long): KeyLog {
        val log = if (nowMs - typedAtMs >= PAUSE_MS) endLine() else this
        return log.copy(typing = log.typing + text, typedAtMs = nowMs)
    }

    /**
     * A code that a scanner put on the clipboard (as the LANDI M20's does). It is complete, so it
     * is a line of its own, and it says how it came, because that differs between scanners.
     */
    fun copied(text: String): KeyLog =
        if (text.isBlank()) this else copy(lines = (listOf("${text.trim()} (via the clipboard)") + lines).take(LINES_SHOWN))

    private fun endLine(): KeyLog = if (typing.isEmpty()) this else copy(lines = (listOf(typing) + lines).take(LINES_SHOWN), typing = "")

    companion object {
        private const val KEYS_SHOWN = 8
        private const val LINES_SHOWN = 5
        private const val PAUSE_MS = 1000L

        /** "KEYCODE_VOLUME_UP" becomes "Volume up"; a code without a name stays a number. */
        fun keyName(constant: String): String =
            if (constant.all(Char::isDigit)) "Key code $constant"
            else constant.removePrefix("KEYCODE_").replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
    }
}
