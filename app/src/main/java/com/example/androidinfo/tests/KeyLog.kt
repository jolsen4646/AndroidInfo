package com.example.androidinfo.tests

/** One key that was pressed: Android's name for it, and the input device it came from. */
data class KeyPress(val name: String, val device: String)

/**
 * What the key and scanner test has received so far. A barcode scanner that types like a keyboard
 * sends one key per character and usually ends with Enter or Tab, so [lines] holds whole codes.
 */
data class KeyLog(val keys: List<KeyPress> = emptyList(), val lines: List<String> = emptyList(), val typing: String = "") {
    /** [character] is what the key types, or null for a key such as Volume up. */
    fun pressed(press: KeyPress, character: Char?): KeyLog {
        val log = copy(keys = (listOf(press) + keys).take(KEYS_SHOWN))
        return when {
            character == '\n' || character == '\r' || character == '\t' -> log.endLine()
            character == null || character < ' ' -> log
            else -> log.copy(typing = typing + character)
        }
    }

    /** Text that arrived whole, not key by key. */
    fun received(text: String): KeyLog =
        text.split('\r', '\n', '\t').let { parts ->
            parts.dropLast(1).fold(this) { log, part -> log.copy(typing = log.typing + part).endLine() }.let { it.copy(typing = it.typing + parts.last()) }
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

        /** "KEYCODE_VOLUME_UP" becomes "Volume up"; a code without a name stays a number. */
        fun keyName(constant: String): String =
            if (constant.all(Char::isDigit)) "Key code $constant"
            else constant.removePrefix("KEYCODE_").replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
    }
}
