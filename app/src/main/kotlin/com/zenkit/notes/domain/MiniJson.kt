package com.zenkit.notes.domain

/**
 * Tiny dependency-free JSON reader/writer used for block storage and local backups.
 * Values are represented as Map<String, Any?>, List<Any?>, String, Double, Boolean and null.
 */
object MiniJson {
    /** Deepest object / array nesting accepted by [parse]; far above any block or backup structure. */
    const val MAX_DEPTH = 64

    fun stringify(value: Any?): String = buildString { write(value, this) }

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.atEnd()) throw IllegalArgumentException("Unexpected trailing content at ${parser.position}")
        return value
    }

    fun parseOrNull(text: String): Any? = runCatching { parse(text) }.getOrNull()

    fun parseObject(text: String): Map<String, Any?>? = parseOrNull(text) as? Map<String, Any?>

    private fun write(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is String -> writeString(value, out)
            is Boolean -> out.append(if (value) "true" else "false")
            is Int, is Long -> out.append(value.toString())
            is Float -> write(value.toDouble(), out)
            is Double -> {
                if (!value.isFinite()) out.append("null")
                else if (value == value.toLong().toDouble()) out.append(value.toLong().toString())
                else out.append(value.toString())
            }
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(key.toString(), out)
                    out.append(':')
                    write(item, out)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    write(item, out)
                }
                out.append(']')
            }
            else -> writeString(value.toString(), out)
        }
    }

    private fun writeString(value: String, out: StringBuilder) {
        out.append('"')
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            when (ch) {
                '"' -> { out.append("\\\""); index++ }
                '\\' -> { out.append("\\\\"); index++ }
                '\n' -> { out.append("\\n"); index++ }
                '\r' -> { out.append("\\r"); index++ }
                '\t' -> { out.append("\\t"); index++ }
                '\b' -> { out.append("\\b"); index++ }
                '\u000C' -> { out.append("\\f"); index++ }
                else -> when {
                    ch < ' ' -> {
                        out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                        index++
                    }
                    ch.isHighSurrogate() &&
                        index + 1 < value.length &&
                        value[index + 1].isLowSurrogate() -> {
                        out.append(ch).append(value[index + 1])
                        index += 2
                    }
                    // Unpaired surrogates are escaped so they survive UTF-8 storage (for
                    // example SQLite or backup files) instead of turning into '?' characters.
                    ch.isSurrogate() -> {
                        out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                        index++
                    }
                    else -> { out.append(ch); index++ }
                }
            }
        }
        out.append('"')
    }

    private class Parser(private val source: String) {
        var position: Int = 0

        /** Current container nesting level; bounded so hostile / corrupt input cannot overflow the stack. */
        private var depth: Int = 0

        fun atEnd(): Boolean = position >= source.length

        fun skipWhitespace() {
            while (position < source.length && source[position].isWhitespace()) position++
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (atEnd()) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = source[position]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> {
                    if (ch == '-' || ch in '0'..'9') parseNumber()
                    else throw IllegalArgumentException("Unexpected char '$ch' at $position")
                }
            }
        }

        private fun enterContainer() {
            depth++
            if (depth > MAX_DEPTH) {
                throw IllegalArgumentException("JSON nested too deeply at $position")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            enterContainer()
            try {
                position++ // {
                val result = LinkedHashMap<String, Any?>()
                skipWhitespace()
                if (peek() == '}') { position++; return result }
                while (true) {
                    skipWhitespace()
                    val key = parseString()
                    skipWhitespace()
                    if (peek() != ':') throw IllegalArgumentException("Expected ':' at $position")
                    position++
                    result[key] = parseValue()
                    skipWhitespace()
                    when (peek()) {
                        ',' -> position++
                        '}' -> { position++; return result }
                        else -> throw IllegalArgumentException("Expected ',' or '}' at $position")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseArray(): List<Any?> {
            enterContainer()
            try {
                position++ // [
                val result = ArrayList<Any?>()
                skipWhitespace()
                if (peek() == ']') { position++; return result }
                while (true) {
                    result.add(parseValue())
                    skipWhitespace()
                    when (peek()) {
                        ',' -> position++
                        ']' -> { position++; return result }
                        else -> throw IllegalArgumentException("Expected ',' or ']' at $position")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseString(): String {
            if (peek() != '"') throw IllegalArgumentException("Expected string at $position")
            position++
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) throw IllegalArgumentException("Unterminated string")
                val ch = source[position++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (atEnd()) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = source[position++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                if (position + 4 > source.length) throw IllegalArgumentException("Bad unicode escape")
                                val hex = source.substring(position, position + 4)
                                position += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException("Unknown escape \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
        }

        private fun parseNumber(): Double {
            val start = position
            if (peek() == '-') position++
            while (!atEnd() && (source[position].isDigit() || source[position] in ".eE+-")) position++
            val token = source.substring(start, position)
            val number = token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number '$token' at $start")
            if (!number.isFinite()) throw IllegalArgumentException("Non-finite number '$token' at $start")
            return number
        }

        private fun expect(literal: String) {
            if (!source.startsWith(literal, position)) throw IllegalArgumentException("Expected $literal at $position")
            position += literal.length
        }

        private fun peek(): Char = if (atEnd()) '\u0000' else source[position]
    }
}

internal fun Map<String, Any?>.str(key: String, fallback: String = ""): String = (this[key] as? String) ?: fallback
internal fun Map<String, Any?>.long(key: String, fallback: Long = 0L): Long = (this[key] as? Number)?.toLong() ?: fallback
internal fun Map<String, Any?>.int(key: String, fallback: Int = 0): Int = (this[key] as? Number)?.toInt() ?: fallback
internal fun Map<String, Any?>.bool(key: String, fallback: Boolean = false): Boolean = (this[key] as? Boolean) ?: fallback
internal fun Map<String, Any?>.obj(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>
internal fun Map<String, Any?>.list(key: String): List<Any?> = (this[key] as? List<*>)?.map { it } ?: emptyList()
