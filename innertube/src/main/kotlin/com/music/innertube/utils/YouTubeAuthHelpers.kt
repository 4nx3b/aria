// Attribution: YouTube auth cookie and brand-account helpers ported directly
// from Mochy-Music (https://github.com/realidkroo/Mochy-Music, GPL-3.0).
package com.music.innertube.utils

/** True when the cookie jar holds any Google/YouTube SAPISID signing credential. */
fun hasYouTubeAuthCookie(cookie: String?): Boolean {
    if (cookie.isNullOrBlank()) return false
    val parsed = parseCookieString(cookie)
    return !parsed["SAPISID"].isNullOrBlank() ||
        !parsed["__Secure-3PAPISID"].isNullOrBlank() ||
        !parsed["__Secure-1PAPISID"].isNullOrBlank()
}

/** Normalizes YouTube's DATASYNC_ID (Brand Account: "pageId||ownerId", Personal: "ownerId||"). */
fun normalizeDataSyncId(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
    return if ("||" in trimmed) {
        trimmed.substringBefore("||").ifBlank { trimmed.substringAfter("||") }.trim().ifBlank { null }
    } else {
        trimmed
    }
}

/** Extracts Brand Account X-Goog-PageId when DATASYNC_ID has both sides populated ("pageId||ownerId"). */
fun extractBrandPageId(explicitPageId: String?, rawDataSyncId: String?): String? {
    explicitPageId?.trim()?.takeIf { it.isNotEmpty() && it != "null" }?.let { return it }
    val trimmed = rawDataSyncId?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
    if ("||" !in trimmed) return null
    val left = trimmed.substringBefore("||").trim()
    val right = trimmed.substringAfter("||").trim()
    return if (left.isNotEmpty() && right.isNotEmpty()) left else null
}
