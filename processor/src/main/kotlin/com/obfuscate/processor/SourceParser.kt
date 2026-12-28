package com.obfuscate.processor

// Text parsing of property initialisers: KSP does not expose them. No KSP types here, so that it can be unit tested.

internal sealed class Initializer {
    /** A literal (one value) or a collection call of literals. */
    data class Literals(val values: List<String>, val isCollection: Boolean) : Initializer()

    data class Unsupported(val reason: String) : Initializer()
}

private val COLLECTION_CALLS = setOf("arrayOf", "listOf", "mutableListOf", "setOf", "mutableSetOf")

/** An optional type and then "=", directly after the property name. */
private val ASSIGNMENT = Regex("""`?\s*(?::\s*[\w.]+\s*(?:<[^=(){}]*>)?\s*\??)?\s*=(?!=)\s*""")
private val TRIM_CALL = Regex("""\s*\.\s*(trimIndent|trimMargin)\s*\(\s*""")
private val COLLECTION_START = Regex("""(\w+)\s*(?:<[^=(){}]*>)?\s*\(""")

/** Reads the initialiser of the val / var [name] that is declared on line [line] (1-based) or after it. */
internal fun parseInitializer(source: String, line: Int, name: String): Initializer {
    val text = source.replace("\r\n", "\n")
    // code: comments blanked. skeleton: string contents blanked too. Both keep every index and newline.
    val code = text.toCharArray()
    val skeleton = text.toCharArray()
    blank(text, code, skeleton)

    var offset = 0
    repeat(line - 1) {
        val newline = text.indexOf('\n', offset)
        if (newline >= 0) offset = newline + 1
    }
    val bare = String(skeleton)
    val declaration = Regex("""\b(?:val|var)\s+`?""" + Regex.escape(name) + """(?!\w)""").find(bare, offset)
        ?: return Initializer.Unsupported("declaration not found")
    val assignment = ASSIGNMENT.matchAt(bare, declaration.range.last + 1)
        ?: return Initializer.Unsupported("not initialised with a literal")

    return Parser(String(code), bare).initializer(assignment.range.last + 1)
}

private class Parser(private val code: String, private val skeleton: String) {

    private var position = 0
    private var failure = "not initialised with a literal"

    fun initializer(start: Int): Initializer {
        position = start
        val result = if (code.startsWith("\"", start)) {
            literal()?.let { Initializer.Literals(listOf(it), isCollection = false) }
        } else {
            collection()?.let { Initializer.Literals(it, isCollection = true) }
        }
        if (result == null) return Initializer.Unsupported(failure)
        if (!endsHere()) return Initializer.Unsupported("the literal is only part of the expression")
        return result
    }

    private fun collection(): List<String>? {
        val call = COLLECTION_START.matchAt(code, position) ?: return null
        if (call.groupValues[1] !in COLLECTION_CALLS) return null
        position = call.range.last + 1
        val values = mutableListOf<String>()
        while (true) {
            skipWhitespace()
            if (take(')')) return values
            values += literal() ?: return null
            skipWhitespace()
            if (!take(',')) return if (take(')')) values else null
        }
    }

    private fun literal(): String? {
        if (!code.startsWith("\"", position)) return null
        val end = literalEnd(code, position)
        if (end < 0) return null
        val raw = code.startsWith("\"\"\"", position)
        val quotes = if (raw) 3 else 1
        val content = code.substring(position + quotes, end - quotes)
        position = end
        if (isTemplate(content, raw)) {
            failure = "string templates are not supported"
            return null
        }
        var value = if (raw) content else unescape(content)
        while (true) {
            val trim = TRIM_CALL.matchAt(code, position) ?: return value
            position = trim.range.last + 1
            var prefix: String? = null
            if (code.startsWith("\"", position)) {
                prefix = literal() ?: return null
                skipWhitespace()
            }
            if (!take(')')) return null
            value = when {
                trim.groupValues[1] == "trimIndent" -> value.trimIndent()
                prefix != null -> value.trimMargin(prefix)
                else -> value.trimMargin()
            }
        }
    }

    /** Nothing may follow that would change the value, such as + host or .reversed(). */
    private fun endsHere(): Boolean {
        var i = position
        while (i < skeleton.length && (skeleton[i] == ' ' || skeleton[i] == '\t')) i++
        if (i >= skeleton.length || skeleton[i] in ",);}") return true
        if (skeleton[i] != '\n') return false
        while (i < skeleton.length && skeleton[i].isWhitespace()) i++
        return i >= skeleton.length || skeleton[i] !in ".?+"
    }

    private fun skipWhitespace() {
        while (position < code.length && code[position].isWhitespace()) position++
    }

    private fun take(char: Char): Boolean {
        if (position >= code.length || code[position] != char) return false
        position++
        return true
    }
}

private fun blank(text: String, code: CharArray, skeleton: CharArray) {
    fun erase(target: CharArray, from: Int, to: Int) {
        for (i in from until to) if (target[i] != '\n') target[i] = ' '
    }
    var i = 0
    while (i < text.length) {
        val commentEnd = when {
            text.startsWith("//", i) -> text.indexOf('\n', i).let { if (it < 0) text.length else it }
            text.startsWith("/*", i) -> blockCommentEnd(text, i)
            else -> -1
        }
        when {
            commentEnd >= 0 -> {
                erase(code, i, commentEnd)
                erase(skeleton, i, commentEnd)
                i = commentEnd
            }
            text[i] == '"' -> {
                val end = literalEnd(text, i)
                if (end < 0) {
                    i++
                } else {
                    val quotes = if (text.startsWith("\"\"\"", i)) 3 else 1
                    erase(skeleton, i + quotes, end - quotes)
                    i = end
                }
            }
            text[i] == '\'' -> i = charEnd(text, i)
            text[i] == '`' -> i = text.indexOf('`', i + 1).let { if (it < 0) i + 1 else it + 1 }
            else -> i++
        }
    }
}

/** Block comments nest in Kotlin. */
private fun blockCommentEnd(text: String, start: Int): Int {
    var depth = 0
    var i = start
    while (i < text.length) {
        when {
            text.startsWith("/*", i) -> {
                depth++
                i += 2
            }
            text.startsWith("*/", i) -> {
                depth--
                i += 2
                if (depth == 0) return i
            }
            else -> i++
        }
    }
    return text.length
}

private fun charEnd(text: String, start: Int): Int {
    var i = start + 1
    while (i < text.length && text[i] != '\n') {
        when (text[i]) {
            '\\' -> i += 2
            '\'' -> return i + 1
            else -> i++
        }
    }
    return start + 1
}

/** Index after the closing quote of the literal that starts at [start], or -1. */
private fun literalEnd(text: String, start: Int): Int {
    val raw = text.startsWith("\"\"\"", start)
    var i = start + if (raw) 3 else 1
    while (i < text.length) {
        when {
            raw && text.startsWith("\"\"\"", i) -> {
                var end = i + 3
                while (end < text.length && text[end] == '"') end++ // """a"""" ends with a quote
                return end
            }
            !raw && text[i] == '"' -> return i + 1
            !raw && text[i] == '\\' -> i += 2
            !raw && text[i] == '\n' -> return -1
            text.startsWith("\${", i) -> {
                i = templateEnd(text, i + 2)
                if (i < 0) return -1
            }
            else -> i++
        }
    }
    return -1
}

private fun templateEnd(text: String, start: Int): Int {
    var depth = 1
    var i = start
    while (i >= 0 && i < text.length) {
        when (text[i]) {
            '"' -> i = literalEnd(text, i)
            '\'' -> i = charEnd(text, i)
            '{' -> {
                depth++
                i++
            }
            '}' -> {
                depth--
                i++
                if (depth == 0) return i
            }
            else -> i++
        }
    }
    return -1
}

private fun isTemplate(content: String, raw: Boolean): Boolean {
    var i = 0
    while (i < content.length) {
        if (!raw && content[i] == '\\') {
            i += 2
            continue
        }
        val next = content.getOrNull(i + 1)
        if (content[i] == '$' && next != null && (next.isLetter() || next in "_{`")) return true
        i++
    }
    return false
}

private fun unescape(content: String): String {
    val result = StringBuilder(content.length)
    var i = 0
    while (i < content.length) {
        if (content[i] != '\\' || i + 1 >= content.length) {
            result.append(content[i++])
            continue
        }
        val next = content[i + 1]
        i += 2
        when (next) {
            'n' -> result.append('\n')
            't' -> result.append('\t')
            'r' -> result.append('\r')
            'b' -> result.append('\b')
            'u' -> {
                result.append(content.substring(i, i + 4).toInt(16).toChar())
                i += 4
            }
            else -> result.append(next) // quote, backslash, dollar
        }
    }
    return result.toString()
}

/** API_KEY -> getApiKey, userName -> getUserName, url2 -> getUrl2 */
internal fun accessorName(property: String): String =
    "get" + property.split('_', '-').joinToString("") { part ->
        val word = if (part.any { it.isLowerCase() }) part else part.lowercase()
        word.replaceFirstChar { it.uppercaseChar() }
    }

/** A source literal in which only letters and digits stand for themselves, so nothing wraps or rewrites it. */
internal fun kotlinLiteral(text: String): String = buildString {
    append('"')
    for (char in text) {
        if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9') {
            append(char)
        } else {
            append("\\u").append(char.code.toString(16).padStart(4, '0'))
        }
    }
    append('"')
}
