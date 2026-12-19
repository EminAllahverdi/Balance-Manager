package com.eminallahverdi.balance.core.model

/** What a change is, which decides its icon, so a long list never needs one picked for each line. */
enum class ChangeKind(val key: String) {
    NEW("new"),
    BETTER("better"),
    FIXED("fixed"),
}

/** One line of what's new, written in both languages the app speaks. */
data class WhatsNewItem(val kind: ChangeKind, val english: String, val azerbaijani: String) {
    fun text(azerbaijani: Boolean): String = if (azerbaijani) this.azerbaijani else english
}

/** What one release brought. [version] is its name, like 1.11.0, as tagged. */
data class WhatsNewSection(val version: String, val items: List<WhatsNewItem>)

/**
 * Reads `whats-new.txt`: a `## 1.11.0` heading per release, newest first, then one line per change, `kind | English |
 * Azərbaycanca`. Blank lines and lines starting with `#` (but not `##`) are left out, and so is a line that doesn't
 * have all three parts, so a slip in the file never shows half a line.
 */
fun parseWhatsNew(text: String): List<WhatsNewSection> {
    val sections = mutableListOf<WhatsNewSection>()
    var version: String? = null
    var items = mutableListOf<WhatsNewItem>()
    fun close() { version?.let { sections += WhatsNewSection(it, items) } }
    text.lineSequence().map { it.trim() }.forEach { line ->
        when {
            line.startsWith("## ") -> {
                close()
                version = line.removePrefix("## ").trim()
                items = mutableListOf()
            }
            line.isEmpty() || line.startsWith("#") -> Unit
            else -> parseWhatsNewLine(line)?.let { items += it }
        }
    }
    close()
    return sections
}

/** One `kind | English | Azərbaycanca` line, or null when it isn't one. */
fun parseWhatsNewLine(line: String): WhatsNewItem? {
    val parts = line.split('|').map { it.trim() }
    if (parts.size != 3 || parts.any { it.isEmpty() }) return null
    val kind = ChangeKind.entries.firstOrNull { it.key == parts[0].lowercase() } ?: return null
    return WhatsNewItem(kind, parts[1], parts[2])
}

/** Where a release's notes on GitHub keep their lines for the app, out of sight on the page. */
const val WHATS_NEW_START = "<!-- cibim-whats-new"
const val WHATS_NEW_END = "-->"

/** The lines CI put in a release's notes between [WHATS_NEW_START] and [WHATS_NEW_END]; none when it has none. */
fun whatsNewInReleaseNotes(body: String): List<WhatsNewItem> {
    val start = body.indexOf(WHATS_NEW_START).takeIf { it >= 0 } ?: return emptyList()
    val from = start + WHATS_NEW_START.length
    val end = body.indexOf(WHATS_NEW_END, from).takeIf { it >= 0 } ?: return emptyList()
    return body.substring(from, end).lineSequence().mapNotNull { parseWhatsNewLine(it.trim()) }.toList()
}

/**
 * Whether a release tagged [tag] (v1.11.0) is newer than the installed [versionName] (1.10.1). Numbers compare as
 * numbers, so 1.10.0 is newer than 1.9.0, and a tag that isn't a version never is.
 */
fun isNewerRelease(tag: String, versionName: String): Boolean {
    val remote = versionParts(tag.removePrefix("v")) ?: return false
    val installed = versionParts(versionName) ?: return true
    for (i in 0 until maxOf(remote.size, installed.size)) {
        val r = remote.getOrElse(i) { 0 }
        val l = installed.getOrElse(i) { 0 }
        if (r != l) return r > l
    }
    return false
}

private fun versionParts(name: String): List<Int>? =
    name.substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }.takeIf { it.isNotEmpty() }

/** A Cibim Dev release's build number, the count of commits: dev-95 is 95. */
fun devBuildNumber(tag: String): Long? = tag.removePrefix("dev-").takeIf { tag.startsWith("dev-") }?.toLongOrNull()
