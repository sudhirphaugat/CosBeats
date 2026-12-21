/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

/**
 * Minimal RFC-4180 reader for the exports the importer accepts.
 *
 * Handles a UTF-8 BOM, quoted fields with commas, escaped quotes and embedded
 * newlines, and both LF and CRLF. Returns each row keyed by a lowercased header
 * name so callers can tolerate the header drift between export versions.
 */
internal object ImportCsv {

    fun rows(text: String): List<Map<String, String>> {
        val clean = text.removePrefix("\uFEFF")
        if (clean.isBlank()) return emptyList()
        val parsed = parse(clean)
        if (parsed.size < 2) return emptyList()
        val headers = parsed.first().map { it.trim().lowercase() }
        return parsed.drop(1).mapNotNull { row ->
            if (row.all { it.isBlank() }) return@mapNotNull null
            headers.mapIndexedNotNull { index, header ->
                if (header.isEmpty()) null else header to row.getOrElse(index) { "" }.trim()
            }.toMap().takeIf { it.isNotEmpty() }
        }
    }

    internal fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    }
                    quoted = false
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> if (field.isEmpty()) quoted = true else field.append(c)
                    ',' -> {
                        row.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> if (i + 1 < text.length && text[i + 1] == '\n') {
                        // Consume the LF with this CR.
                    } else {
                        row.add(field.toString())
                        field.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                    }
                    '\n' -> {
                        row.add(field.toString())
                        field.setLength(0)
                        rows.add(row)
                        row = mutableListOf()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }
}
