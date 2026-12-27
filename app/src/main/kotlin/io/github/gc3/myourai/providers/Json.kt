package io.github.gc3.myourai.providers

/** Just enough JSON for provider messages, with no library. */
internal fun jsonString(text: String): String = buildString {
    append('"')
    for (c in text) when {
        c == '"' || c == '\\' -> append('\\').append(c)
        c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
        else -> append(c)
    }
    append('"')
}

/** Objects become maps, arrays lists and numbers doubles. Bad input throws IllegalArgumentException. */
internal fun parseJson(text: String): Any? = JsonReader(text).document()

private const val MAX_DEPTH = 64

private class JsonReader(private val text: String) {
    private var at = 0

    fun document(): Any? = value(0).also {
        space()
        require(at == text.length)
    }

    private fun space() {
        while (at < text.length && text[at].isWhitespace()) at++
    }

    private fun peek(): Char {
        space()
        require(at < text.length)
        return text[at]
    }

    private fun eat(c: Char): Boolean = (peek() == c).also { if (it) at++ }

    private fun expect(c: Char) = require(eat(c))

    private fun value(depth: Int): Any? {
        require(depth < MAX_DEPTH)
        return when (peek()) {
            '{' -> map(depth)
            '[' -> list(depth)
            '"' -> string()
            't' -> word("true", true)
            'f' -> word("false", false)
            'n' -> word("null", null)
            else -> number()
        }
    }

    private fun map(depth: Int): Map<String, Any?> {
        expect('{')
        val result = LinkedHashMap<String, Any?>()
        if (eat('}')) return result
        do {
            val name = string()
            expect(':')
            result[name] = value(depth + 1)
        } while (eat(','))
        expect('}')
        return result
    }

    private fun list(depth: Int): List<Any?> {
        expect('[')
        val result = ArrayList<Any?>()
        if (eat(']')) return result
        do {
            result.add(value(depth + 1))
        } while (eat(','))
        expect(']')
        return result
    }

    private fun take(): Char {
        require(at < text.length)
        return text[at++]
    }

    private fun string(): String {
        expect('"')
        val result = StringBuilder()
        while (true) {
            val c = take()
            if (c == '"') return result.toString()
            if (c != '\\') {
                result.append(c)
                continue
            }
            when (val escaped = take()) {
                '"', '\\', '/' -> result.append(escaped)
                'b' -> result.append('\b')
                'f' -> result.append('\u000c')
                'n' -> result.append('\n')
                'r' -> result.append('\r')
                't' -> result.append('\t')
                'u' -> {
                    require(at + 4 <= text.length)
                    result.append(text.substring(at, at + 4).toInt(16).toChar())
                    at += 4
                }
                else -> throw IllegalArgumentException("bad escape")
            }
        }
    }

    private fun word(word: String, value: Any?): Any? {
        require(text.startsWith(word, at))
        at += word.length
        return value
    }

    private fun number(): Double {
        val start = at
        while (at < text.length && text[at] in "+-.eE0123456789") at++
        return text.substring(start, at).toDouble()
    }
}
