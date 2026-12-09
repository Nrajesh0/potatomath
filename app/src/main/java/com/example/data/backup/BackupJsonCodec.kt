package com.example.data.backup

/**
 * Minimal RFC-8259 JSON encoder and recursive-descent parser for local backups.
 */
internal sealed interface JValue {
    data class JObject(val entries: LinkedHashMap<String, JValue> = LinkedHashMap()) : JValue {
        operator fun get(key: String): JValue? = entries[key]
        fun put(key: String, value: JValue) {
            entries[key] = value
        }
        fun putString(key: String, value: String?) {
            entries[key] = if (value == null) JNull else JString(value)
        }
        fun putInt(key: String, value: Int) {
            entries[key] = JNumber(value.toString())
        }
        fun putLong(key: String, value: Long) {
            entries[key] = JNumber(value.toString())
        }
        fun putDouble(key: String, value: Double) {
            val safe = if (value.isFinite()) value else 0.0
            entries[key] = JNumber(safe.toString())
        }
        fun putFloat(key: String, value: Float) {
            val safe = if (value.isFinite()) value else 0f
            entries[key] = JNumber(safe.toDouble().toString())
        }
        fun putBoolean(key: String, value: Boolean) {
            entries[key] = JBool(value)
        }

        fun optString(key: String, default: String = ""): String =
            (entries[key] as? JString)?.value ?: default

        fun optNullableString(key: String): String? =
            (entries[key] as? JString)?.value

        fun optInt(key: String, default: Int = 0): Int = when (val v = entries[key]) {
            is JNumber -> v.asLongOrNull()?.toInt() ?: v.asDoubleOrNull()?.toInt() ?: default
            is JString -> v.value.toIntOrNull() ?: default
            else -> default
        }

        fun optLong(key: String, default: Long = 0L): Long = when (val v = entries[key]) {
            is JNumber -> v.asLongOrNull() ?: v.asDoubleOrNull()?.toLong() ?: default
            is JString -> v.value.toLongOrNull() ?: default
            else -> default
        }

        fun optDouble(key: String, default: Double = 0.0): Double = when (val v = entries[key]) {
            is JNumber -> v.asDoubleOrNull()?.takeIf { it.isFinite() } ?: default
            is JString -> v.value.toDoubleOrNull()?.takeIf { it.isFinite() } ?: default
            else -> default
        }

        fun optFloat(key: String, default: Float = 0f): Float =
            optDouble(key, default.toDouble()).toFloat()

        fun optBoolean(key: String, default: Boolean = false): Boolean = when (val v = entries[key]) {
            is JBool -> v.value
            is JNumber -> (v.asLongOrNull() ?: 0L) != 0L
            is JString -> v.value.equals("true", ignoreCase = true)
            else -> default
        }

        fun optObject(key: String): JObject? = entries[key] as? JObject
        fun optArray(key: String): JArray? = entries[key] as? JArray
    }

    data class JArray(val items: MutableList<JValue> = mutableListOf()) : JValue {
        fun add(value: JValue) {
            items.add(value)
        }
    }

    data class JString(val value: String) : JValue
    data class JNumber(val raw: String) : JValue {
        fun asLongOrNull(): Long? = raw.toLongOrNull()
        fun asDoubleOrNull(): Double? = raw.toDoubleOrNull()
    }
    data class JBool(val value: Boolean) : JValue
    data object JNull : JValue
}

internal class JsonParseException(message: String) : IllegalArgumentException(message)

internal object BackupJsonCodec {

    private const val MAX_NESTING_DEPTH = 48

    fun encode(value: JValue, pretty: Boolean = false): String {
        val sb = StringBuilder(2048)
        writeValue(value, sb, pretty, indent = 0)
        return sb.toString()
    }

    fun parse(input: String): JValue {
        val parser = Parser(input)
        val result = parser.parseValue(depth = 0)
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw JsonParseException("Unexpected trailing characters at position ${parser.pos}")
        }
        return result
    }

    private fun writeValue(value: JValue, sb: StringBuilder, pretty: Boolean, indent: Int) {
        when (value) {
            is JValue.JNull -> sb.append("null")
            is JValue.JBool -> sb.append(if (value.value) "true" else "false")
            is JValue.JNumber -> sb.append(value.raw)
            is JValue.JString -> writeEscapedString(value.value, sb)
            is JValue.JArray -> {
                if (value.items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                value.items.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, indent + 2)
                    }
                    writeValue(item, sb, pretty, indent + 2)
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, indent)
                }
                sb.append(']')
            }
            is JValue.JObject -> {
                if (value.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                var first = true
                for ((k, v) in value.entries) {
                    if (!first) sb.append(',')
                    first = false
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, indent + 2)
                    }
                    writeEscapedString(k, sb)
                    sb.append(if (pretty) ": " else ":")
                    writeValue(v, sb, pretty, indent + 2)
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, indent)
                }
                sb.append('}')
            }
        }
    }

    private fun appendIndent(sb: StringBuilder, spaces: Int) {
        repeat(spaces) { sb.append(' ') }
    }

    private fun writeEscapedString(text: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        var pos: Int = 0
            private set

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\r', '\n' -> pos++
                    else -> return
                }
            }
        }

        fun parseValue(depth: Int): JValue {
            if (depth > MAX_NESTING_DEPTH) {
                throw JsonParseException("JSON nesting exceeds limit")
            }
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("Unexpected end of JSON input")
            return when (src[pos]) {
                '{' -> parseObject(depth + 1)
                '[' -> parseArray(depth + 1)
                '"' -> JValue.JString(parseString())
                't' -> parseLiteral("true", JValue.JBool(true))
                'f' -> parseLiteral("false", JValue.JBool(false))
                'n' -> parseLiteral("null", JValue.JNull)
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonParseException("Unexpected character '${src[pos]}' at position $pos")
            }
        }

        private fun parseObject(depth: Int): JValue.JObject {
            pos++ // '{'
            val obj = JValue.JObject()
            skipWhitespace()
            if (!isAtEnd() && src[pos] == '}') {
                pos++
                return obj
            }
            while (true) {
                skipWhitespace()
                if (isAtEnd() || src[pos] != '"') {
                    throw JsonParseException("Expected object key string at position $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (isAtEnd() || src[pos] != ':') {
                    throw JsonParseException("Expected ':' after object key at position $pos")
                }
                pos++
                val value = parseValue(depth)
                obj.put(key, value)
                skipWhitespace()
                if (isAtEnd()) throw JsonParseException("Unterminated JSON object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return obj
                    }
                    else -> throw JsonParseException("Expected ',' or '}' in object at position $pos")
                }
            }
        }

        private fun parseArray(depth: Int): JValue.JArray {
            pos++ // '['
            val arr = JValue.JArray()
            skipWhitespace()
            if (!isAtEnd() && src[pos] == ']') {
                pos++
                return arr
            }
            while (true) {
                val value = parseValue(depth)
                arr.add(value)
                skipWhitespace()
                if (isAtEnd()) throw JsonParseException("Unterminated JSON array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return arr
                    }
                    else -> throw JsonParseException("Expected ',' or ']' in array at position $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw JsonParseException("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw JsonParseException("Incomplete unicode escape at position $pos")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonParseException("Invalid unicode escape \\u$hex")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw JsonParseException("Invalid escape '\\$esc' at position ${pos - 1}")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw JsonParseException("Unescaped control character in string at position ${pos - 1}")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw JsonParseException("Unterminated JSON string")
        }

        private fun parseLiteral(expected: String, value: JValue): JValue {
            if (!src.regionMatches(pos, expected, 0, expected.length)) {
                throw JsonParseException("Expected '$expected' at position $pos")
            }
            pos += expected.length
            return value
        }

        private fun parseNumber(): JValue.JNumber {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            if (pos >= src.length || src[pos] !in '0'..'9') {
                throw JsonParseException("Invalid number at position $start")
            }
            if (src[pos] == '0') {
                pos++
            } else {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && src[pos] == '.') {
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonParseException("Invalid decimal fraction at position $pos")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonParseException("Invalid exponent at position $pos")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            return JValue.JNumber(src.substring(start, pos))
        }
    }
}
