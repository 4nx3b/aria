package com.aria.music.ui.player

/** Title/artist normalization helpers used by Mochy's SongVersions.kt. */
fun normalizeCanvasSongTitle(title: String): String = title
    .lowercase()
    .replace(Regex("""\s*[\(\[](?:official|lyrics?|audio|video|music video|hd|4k|visualizer|remaster(?:ed)?|mv).*?[\)\]]""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""\s*(?:feat\.?|ft\.?)\s+.*$""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
    .replace(Regex("""\s+"""), " ")
    .trim()

fun normalizeCanvasArtistName(artist: String): String = artist
    .lowercase()
    .removeSuffix(" - topic")
    .substringBefore(",")
    .substringBefore(" feat.")
    .substringBefore(" ft.")
    .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
    .replace(Regex("""\s+"""), " ")
    .trim()
