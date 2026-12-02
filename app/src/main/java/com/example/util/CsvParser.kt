package com.example.util

/** Minimal CSV reader: commas or semicolons, double quotes, BOM and CRLF tolerant. */
object CsvParser {
    fun parse(raw: String): List<List<String>> {
        val text = raw.removePrefix("﻿")
        if (text.isBlank()) return emptyList()
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val sep = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                    c == '"' -> inQuotes = false
                    else -> cell.append(c)
                }
                c == '"' -> inQuotes = true
                c == sep -> { row.add(cell.toString()); cell.clear() }
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.clear()
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }

    /** True when the first row looks like column titles (the cost/price columns are not numbers). */
    fun looksLikeHeader(row: List<String>): Boolean {
        val numeric = row.drop(3).take(4).count { it.trim().replace(',', '.').toDoubleOrNull() != null }
        return numeric == 0
    }
}
