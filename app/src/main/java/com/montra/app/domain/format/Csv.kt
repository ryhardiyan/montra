package com.montra.app.domain.format

/** Minimal RFC-4180 CSV encoder/decoder used for transaction export and import. */
object Csv {
    fun encode(rows: List<List<String>>): String {
        val sb = StringBuilder()
        for (row in rows) {
            row.forEachIndexed { index, value ->
                if (index > 0) sb.append(',')
                sb.append(escape(value))
            }
            sb.append("\r\n")
        }
        return sb.toString()
    }

    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || value.startsWith(" ") || value.endsWith(" ")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value

    /** Parses CSV text. Returns rows; throws IllegalArgumentException on malformed quoting. */
    fun parse(text: String): List<List<String>> {
        val input = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        var fieldStarted = false
        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    }
                    inQuotes = false
                } else {
                    field.append(c)
                }
                i++
                continue
            }
            when (c) {
                '"' -> {
                    if (fieldStarted || field.isNotEmpty()) throw IllegalArgumentException("Unexpected quote")
                    inQuotes = true
                    fieldStarted = true
                }
                ',' -> {
                    row.add(field.toString())
                    field.clear()
                    fieldStarted = false
                }
                '\r' -> {
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                    row.add(field.toString())
                    field.clear()
                    fieldStarted = false
                    if (row.any { it.isNotEmpty() } || row.size > 1) rows.add(row)
                    row = mutableListOf()
                }
                '\n' -> {
                    row.add(field.toString())
                    field.clear()
                    fieldStarted = false
                    if (row.any { it.isNotEmpty() } || row.size > 1) rows.add(row)
                    row = mutableListOf()
                }
                else -> {
                    field.append(c)
                    fieldStarted = true
                }
            }
            i++
        }
        if (inQuotes) throw IllegalArgumentException("Unterminated quoted field")
        if (field.isNotEmpty() || row.isNotEmpty() || fieldStarted) {
            row.add(field.toString())
            if (row.any { it.isNotEmpty() } || row.size > 1) rows.add(row)
        }
        return rows
    }
}
