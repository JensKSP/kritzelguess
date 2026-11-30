/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.data

import java.util.Locale

data class Label(val id: String, val displayName: String)

class LabelCatalog private constructor(val entries: List<Label>) {
    val ids: List<String> = entries.map { it.id }

    fun displayName(id: String): String = (entries.firstOrNull { it.id == id }?.displayName ?: id).replace('_', ' ')

    companion object {
        fun parse(text: String): LabelCatalog {
            val lines =
                text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n').toMutableList()
            // Permit terminal newlines, but never silently remove an interior empty class.
            while (lines.isNotEmpty() && lines.last().isBlank()) lines.removeAt(lines.lastIndex)
            require(lines.isNotEmpty()) { "Label catalog is empty" }
            val entries = lines.map { line ->
                val display = line.trim()
                require(display.isNotEmpty()) { "Interior blank label entry" }
                Label(display.lowercase(Locale.ROOT), display)
            }
            require(entries.map { it.id }.distinct().size == entries.size) { "Duplicate canonical label IDs" }
            return LabelCatalog(entries)
        }
    }
}
