// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim: Turkish letter case.
package com.flx_apps.digitaldetox.uihider.script

import java.util.Locale

/**
 * Looks for whole words or phrases in any letter case, so "art" does not match "party". Letter case
 * is compared twice, by the usual rules and by the Turkish ones, where I goes with ı and İ with i.
 */
class WordMatcher(words: List<String>) {

    private val words = words.map { it.trim() }.filter { it.isNotEmpty() }
    private val lowerWords = LOWERCASE.map { lower -> this.words.map(lower) }

    fun matches(text: String?): Boolean {
        if (text.isNullOrEmpty() || words.isEmpty()) return false
        return LOWERCASE.indices.any { i ->
            val lower = LOWERCASE[i](text)
            lowerWords[i].any { hasWord(lower, it) }
        }
    }

    private fun hasWord(text: String, word: String): Boolean {
        var start = text.indexOf(word)
        while (start != -1) {
            if (isWordEdge(text, start) && isWordEdge(text, start + word.length)) return true
            start = text.indexOf(word, start + 1)
        }
        return false
    }

    private fun isWordEdge(text: String, index: Int): Boolean =
        index == 0 || index == text.length || !isWordPart(text[index - 1]) || !isWordPart(text[index])

    private fun isWordPart(char: Char): Boolean = when (Character.getType(char).toByte()) {
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK -> true
        else -> char.isLetterOrDigit()
    } && Character.UnicodeScript.of(char.code) !in SCRIPTS_WITHOUT_SPACES

    companion object {
        private val TURKISH = Locale.forLanguageTag("tr")

        // The usual rules turn İ into an i with a second dot, which no one types.
        private val LOWERCASE = listOf<(String) -> String>(
            { it.replace('İ', 'i').lowercase() },
            { it.lowercase(TURKISH) }
        )

        // These run words together, or glue endings onto them, so a word has no edge to look for.
        private val SCRIPTS_WITHOUT_SPACES = setOf(
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.THAI,
            Character.UnicodeScript.LAO,
            Character.UnicodeScript.KHMER,
            Character.UnicodeScript.MYANMAR
        )

        /** From a script value: one word or a list of them. */
        fun of(value: Any?): WordMatcher = WordMatcher(
            if (value is List<*>) value.map(Values::stringify) else listOf(Values.stringify(value))
        )
    }
}
