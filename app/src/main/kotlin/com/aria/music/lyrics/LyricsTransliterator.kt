package com.aria.music.lyrics

/**
 * 100% offline, zero-dependency lyrics romanization / transliteration helper.
 * Supports Japanese (Hiragana + Katakana), Korean (Hangul decomposition),
 * Cyrillic, Greek, and Devanagari (Hindi/Sanskrit).
 */
object LyricsTransliterator {
    private val HIRAGANA_DIGRAPHS = mapOf(
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
    )

    private val HIRAGANA = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "wo", 'ん' to "n",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
        'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo",
    )

    private val HANGUL_LEAD = arrayOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
    private val HANGUL_VOWEL = arrayOf("a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i")
    private val HANGUL_TAIL = arrayOf("", "k", "k", "k", "n", "n", "n", "t", "l", "l", "m", "l", "l", "l", "l", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t")

    private val CYRILLIC = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo",
        'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m",
        'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
        'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch",
        'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
        'і' to "i", 'ї' to "yi", 'є' to "ye", 'ґ' to "g",
    )

    private val GREEK = mapOf(
        'α' to "a", 'ά' to "a", 'β' to "v", 'γ' to "g", 'δ' to "d", 'ε' to "e", 'έ' to "e",
        'ζ' to "z", 'η' to "i", 'ή' to "i", 'θ' to "th", 'ι' to "i", 'ί' to "i", 'ϊ' to "i",
        'κ' to "k", 'λ' to "l", 'μ' to "m", 'ν' to "n", 'ξ' to "x", 'ο' to "o", 'ό' to "o",
        'π' to "p", 'ρ' to "r", 'σ' to "s", 'ς' to "s", 'τ' to "t", 'υ' to "y", 'ύ' to "y",
        'φ' to "f", 'χ' to "ch", 'ψ' to "ps", 'ω' to "o", 'ώ' to "o",
    )

    private val DEVANAGARI_CONSONANTS = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh",
        'ष' to "sh", 'स' to "s", 'ह' to "h", 'ळ' to "l",
    )
    private val DEVANAGARI_VOWELS = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ं' to "n", 'ँ' to "n", 'ः' to "h",
    )

    fun hasTransliterableScript(text: String): Boolean = text.any { ch ->
        val code = ch.code
        code in 0x3040..0x30FF || // Kana
            code in 0xAC00..0xD7A3 || // Hangul
            code in 0x0400..0x04FF || // Cyrillic
            code in 0x0370..0x03FF || // Greek
            code in 0x0900..0x097F // Devanagari
    }

    fun romanize(input: String): String? {
        if (!hasTransliterableScript(input)) return null
        val sb = StringBuilder(input.length * 2)
        var i = 0
        var geminate = false
        while (i < input.length) {
            val ch = input[i]
            val code = ch.code
            // Normalize Katakana to Hiragana range
            val normKana = if (code in 0x30A1..0x30F6) (code - 0x60).toChar() else ch
            when {
                normKana == 'っ' -> {
                    geminate = true
                    i++
                }
                normKana == 'ー' -> {
                    sb.lastOrNull()?.takeIf { it in "aeiou" }?.let { sb.append(it) }
                    i++
                }
                i + 1 < input.length -> {
                    val nextKana = input[i + 1].let { if (it.code in 0x30A1..0x30F6) (it.code - 0x60).toChar() else it }
                    val pair = "$normKana$nextKana"
                    val digraph = HIRAGANA_DIGRAPHS[pair]
                    if (digraph != null) {
                        if (geminate) { sb.append(digraph.first()); geminate = false }
                        sb.append(digraph)
                        i += 2
                        continue
                    }
                    val mapped = mapSingleChar(ch, normKana, input.getOrNull(i + 1))
                    if (mapped != null) {
                        if (geminate && mapped.isNotEmpty() && mapped.first() !in "aeiou") {
                            sb.append(mapped.first())
                        }
                        geminate = false
                        sb.append(mapped)
                        i += if (ch in DEVANAGARI_CONSONANTS && input.getOrNull(i + 1)?.let { it == '्' || it in DEVANAGARI_VOWELS } == true) {
                            if (input.getOrNull(i + 1) == '्') 2 else 1
                        } else 1
                        continue
                    }
                    geminate = false
                    sb.append(ch)
                    i++
                }
                else -> {
                    val mapped = mapSingleChar(ch, normKana, null)
                    if (mapped != null) {
                        if (geminate && mapped.isNotEmpty() && mapped.first() !in "aeiou") sb.append(mapped.first())
                        geminate = false
                        sb.append(mapped)
                    } else {
                        geminate = false
                        sb.append(ch)
                    }
                    i++
                }
            }
        }
        return sb.toString().takeIf { it != input }
    }

    private fun mapSingleChar(orig: Char, normKana: Char, next: Char?): String? {
        HIRAGANA[normKana]?.let { return it }
        val code = orig.code
        if (code in 0xAC00..0xD7A3) {
            val idx = code - 0xAC00
            val lead = idx / (21 * 28)
            val vowel = (idx % (21 * 28)) / 28
            val tail = idx % 28
            return HANGUL_LEAD[lead] + HANGUL_VOWEL[vowel] + HANGUL_TAIL[tail]
        }
        CYRILLIC[orig.lowercaseChar()]?.let { m ->
            return if (orig.isUpperCase() && m.isNotEmpty()) m.replaceFirstChar(Char::uppercase) else m
        }
        GREEK[orig.lowercaseChar()]?.let { m ->
            return if (orig.isUpperCase() && m.isNotEmpty()) m.replaceFirstChar(Char::uppercase) else m
        }
        DEVANAGARI_CONSONANTS[orig]?.let { c ->
            val suppressInherentA = next == '्' || (next != null && next in DEVANAGARI_VOWELS)
            return if (suppressInherentA) c else "${c}a"
        }
        DEVANAGARI_VOWELS[orig]?.let { return it }
        return null
    }
}
