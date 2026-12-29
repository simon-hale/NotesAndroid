package com.notes.notes.data

import java.text.Normalizer
import java.util.Locale

/** One batch shares a case-insensitive set of existing, pending and newly assigned local names. */
internal class DownloadNames(initial: Sequence<String>) {
    private val used = initial.mapTo(hashSetOf(), ::key)
    private val next = hashMapOf<String, Int>()

    fun reserve(name: String) {
        used.add(key(name))
    }

    fun allocate(name: String): String {
        val clean = buildString {
            for (c in name.trim()) append(if (c.isISOControl() || c in "/\\:*?\"<>|") '_' else c)
        }.trimEnd('.', ' ').ifEmpty { "download" }
        val dot = clean.lastIndexOf('.')
        val ext = if (dot > 0 && clean.length - dot <= 21) clean.substring(dot) else ""
        val stem = clean.dropLast(ext.length)
        val base = key(clean)
        var index = next[base] ?: 0
        while (true) {
            val tail = if (index == 0) ext else " ($index)$ext"
            val candidate = truncate(stem, 255 - tail.toByteArray().size) + tail
            index++
            if (used.add(key(candidate))) {
                next[base] = index
                return candidate
            }
        }
    }

    private fun key(name: String) = Normalizer.normalize(name, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    private fun truncate(stem: String, budget: Int): String {
        if (stem.length * 3 <= budget) return stem
        var end = 0
        var left = budget
        while (end < stem.length) {
            val c = stem.codePointAt(end)
            left -= when {
                c <= 0x7f -> 1
                c <= 0x7ff -> 2
                c <= 0xffff -> 3
                else -> 4
            }
            if (left < 0) break
            end += Character.charCount(c)
        }
        return stem.substring(0, end)
    }
}
