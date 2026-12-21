package com.example.data.content

import com.example.data.model.KeyboardLayoutType

data class KeySpec(
    val label: String,
    val hint: String? = null,
    val weight: Float = 1f,
    val alternates: List<String> = emptyList(),
    val isSpecial: Boolean = false
)

object KeyboardLayouts {

    val numberRow: List<KeySpec> = (1..9).map {
        KeySpec(label = it.toString(), alternates = listOf(superscriptDigit(it)))
    } + KeySpec(label = "0", alternates = listOf("⁰", "∅", "°"))

    private fun superscriptDigit(d: Int): String = when (d) {
        1 -> "¹"; 2 -> "²"; 3 -> "³"; 4 -> "⁴"; 5 -> "⁵"
        6 -> "⁶"; 7 -> "⁷"; 8 -> "⁸"; 9 -> "⁹"; else -> "⁰"
    }

    val alternatesMap: Map<String, List<String>> = mapOf(
        "a" to listOf("à", "á", "â", "ä", "ã", "å", "æ", "ā"),
        "c" to listOf("ç", "ć", "č"),
        "e" to listOf("è", "é", "ê", "ë", "ē", "ė", "ę"),
        "g" to listOf("ğ", "ġ"),
        "i" to listOf("ì", "í", "î", "ï", "ī", "ı"),
        "l" to listOf("ł"),
        "n" to listOf("ñ", "ń"),
        "o" to listOf("ò", "ó", "ô", "ö", "õ", "ø", "œ", "ō"),
        "s" to listOf("ß", "ś", "š", "ş"),
        "u" to listOf("ù", "ú", "û", "ü", "ū"),
        "y" to listOf("ÿ", "ý"),
        "z" to listOf("ž", "ź", "ż"),
        "." to listOf(",", "?", "!", ":", ";", "'", "\"", "-", "/", "(", ")", "…", "@"),
        "," to listOf(";", ":", "\"", "'", "!", "?", "…"),
        "-" to listOf("_", "–", "—", "•"),
        "$" to listOf("€", "£", "¥", "₹", "₺", "¢", "₩"),
        "?" to listOf("¿", "⁉", "⁈"),
        "!" to listOf("¡", "‼", "⁉"),
        "%" to listOf("‰", "℃", "℉"),
        "=" to listOf("≠", "≈", "≤", "≥", "±"),
        "*" to listOf("†", "‡", "★", "☆", "•")
    )

    private fun letterKey(ch: String, hint: String? = null): KeySpec {
        val lower = ch.lowercase()
        val alts = buildList {
            if (hint != null) add(hint)
            alternatesMap[lower]?.let { addAll(it) }
        }
        return KeySpec(label = ch, hint = hint, alternates = alts)
    }

    fun getLetterRows(layout: KeyboardLayoutType): List<List<KeySpec>> = when (layout) {
        KeyboardLayoutType.QWERTY -> listOf(
            listOf(
                letterKey("q", "1"), letterKey("w", "2"), letterKey("e", "3"),
                letterKey("r", "4"), letterKey("t", "5"), letterKey("y", "6"),
                letterKey("u", "7"), letterKey("i", "8"), letterKey("o", "9"),
                letterKey("p", "0")
            ),
            listOf(
                letterKey("a"), letterKey("s"), letterKey("d"), letterKey("f"),
                letterKey("g"), letterKey("h"), letterKey("j"), letterKey("k"),
                letterKey("l")
            ),
            listOf(
                letterKey("z"), letterKey("x"), letterKey("c"), letterKey("v"),
                letterKey("b"), letterKey("n"), letterKey("m")
            )
        )

        KeyboardLayoutType.AZERTY -> listOf(
            listOf(
                letterKey("a", "1"), letterKey("z", "2"), letterKey("e", "3"),
                letterKey("r", "4"), letterKey("t", "5"), letterKey("y", "6"),
                letterKey("u", "7"), letterKey("i", "8"), letterKey("o", "9"),
                letterKey("p", "0")
            ),
            listOf(
                letterKey("q"), letterKey("s"), letterKey("d"), letterKey("f"),
                letterKey("g"), letterKey("h"), letterKey("j"), letterKey("k"),
                letterKey("l"), letterKey("m")
            ),
            listOf(
                letterKey("w"), letterKey("x"), letterKey("c"), letterKey("v"),
                letterKey("b"), letterKey("n")
            )
        )

        KeyboardLayoutType.QWERTZ -> listOf(
            listOf(
                letterKey("q", "1"), letterKey("w", "2"), letterKey("e", "3"),
                letterKey("r", "4"), letterKey("t", "5"), letterKey("z", "6"),
                letterKey("u", "7"), letterKey("i", "8"), letterKey("o", "9"),
                letterKey("p", "0")
            ),
            listOf(
                letterKey("a"), letterKey("s"), letterKey("d"), letterKey("f"),
                letterKey("g"), letterKey("h"), letterKey("j"), letterKey("k"),
                letterKey("l")
            ),
            listOf(
                letterKey("y"), letterKey("x"), letterKey("c"), letterKey("v"),
                letterKey("b"), letterKey("n"), letterKey("m")
            )
        )

        KeyboardLayoutType.DVORAK -> listOf(
            listOf(
                letterKey("'", "1"), letterKey(",", "2"), letterKey(".", "3"),
                letterKey("p", "4"), letterKey("y", "5"), letterKey("f", "6"),
                letterKey("g", "7"), letterKey("c", "8"), letterKey("r", "9"),
                letterKey("l", "0")
            ),
            listOf(
                letterKey("a"), letterKey("o"), letterKey("e"), letterKey("u"),
                letterKey("i"), letterKey("d"), letterKey("h"), letterKey("t"),
                letterKey("n"), letterKey("s")
            ),
            listOf(
                letterKey("q"), letterKey("j"), letterKey("k"), letterKey("x"),
                letterKey("b"), letterKey("m"), letterKey("w"), letterKey("v"),
                letterKey("z")
            )
        )

        KeyboardLayoutType.COLEMAK -> listOf(
            listOf(
                letterKey("q", "1"), letterKey("w", "2"), letterKey("f", "3"),
                letterKey("p", "4"), letterKey("g", "5"), letterKey("j", "6"),
                letterKey("l", "7"), letterKey("u", "8"), letterKey("y", "9"),
                letterKey(";", "0")
            ),
            listOf(
                letterKey("a"), letterKey("r"), letterKey("s"), letterKey("t"),
                letterKey("d"), letterKey("h"), letterKey("n"), letterKey("e"),
                letterKey("i"), letterKey("o")
            ),
            listOf(
                letterKey("z"), letterKey("x"), letterKey("c"), letterKey("v"),
                letterKey("b"), letterKey("k"), letterKey("m")
            )
        )
    }

    val symbolsPage1: List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) },
        listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map {
            KeySpec(it, alternates = alternatesMap[it].orEmpty())
        },
        listOf("*", "\"", "'", ":", ";", "!", "?").map {
            KeySpec(it, alternates = alternatesMap[it].orEmpty())
        }
    )

    val symbolsPage2: List<List<KeySpec>> = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△").map { KeySpec(it) },
        listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map {
            KeySpec(it, alternates = alternatesMap[it].orEmpty())
        },
        listOf("%", "©", "®", "™", "✓", "[", "]").map {
            KeySpec(it, alternates = alternatesMap[it].orEmpty())
        }
    )

    val numpadRows: List<List<String>> = listOf(
        listOf("1", "2", "3", "-"),
        listOf("4", "5", "6", "+"),
        listOf("7", "8", "9", "/"),
        listOf("*", "0", ".", "=")
    )
}
