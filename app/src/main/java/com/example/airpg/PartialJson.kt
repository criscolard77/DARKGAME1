package com.example.airpg

/** Helpers for reading a JSON reply while it is still arriving token by token. */
object PartialJson {
    /** Pulls the first {...} object out of a reply (drops code fences or stray text around it). */
    fun extractObject(text: String): String {
        val c = text.replace("```json", "").replace("```", "")
        val a = c.indexOf('{')
        val b = c.lastIndexOf('}')
        require(a >= 0 && b > a) { "No JSON in reply" }
        return c.substring(a, b + 1)
    }

    /** Returns the text of a string field so far, even if the closing quote has not arrived yet. */
    fun field(partial: String, key: String): String {
        val k = partial.indexOf("\"" + key + "\"")
        if (k < 0) return ""
        var i = partial.indexOf(':', k + key.length + 2)
        if (i < 0) return ""
        i++
        while (i < partial.length && partial[i].isWhitespace()) i++
        if (i >= partial.length || partial[i] != '"') return ""
        i++
        val sb = StringBuilder()
        while (i < partial.length) {
            val ch = partial[i]
            if (ch == '"') return sb.toString()
            if (ch == '\\') {
                if (i + 1 >= partial.length) return sb.toString()
                val n = partial[i + 1]
                if (n == 'u') {
                    if (i + 6 > partial.length) return sb.toString()
                    sb.append(partial.substring(i + 2, i + 6).toIntOrNull(16)?.toChar() ?: '?')
                    i += 6
                } else {
                    when (n) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> {}
                        else -> sb.append(n)
                    }
                    i += 2
                }
                continue
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
