package com.obfuscate.plugin

/** Compiled by the build, then encrypted and run by StringEncryptTransformerTest. Every readable text says "plain". */
interface Greeter {
    fun greet(name: String): String = "plain interface ${name}!"
}

class Fixture : Greeter {
    private val field = "plain field"

    fun run(): String = buildList {
        add("plain literal")
        add("plain سلام 🦜\n\t\"")
        add(CONST)
        add(field)
        add(greet("x"))
        add(types(7, 8, 9, 10L, 1.5f, 2.5, 'c', true, null, listOf("plain element")))
        add(listOf("a", "b").map { "plain lambda $it" }.toString())
        add(sequence { yield("plain coroutine"); yield("plain template ${field.length}") }.toList().toString())
        add(object { override fun toString() = "plain anonymous" }.toString())
        add(branch("plain key"))
        add(if ("plain literal" === same()) "plain same object" else "plain other object")
        add(Class.forName("java.lang.String").simpleName)
        add(Nested().text)
    }.joinToString("|")

    private fun types(b: Byte, s: Short, i: Int, l: Long, f: Float, d: Double, c: Char, z: Boolean, n: Any?, o: Any) =
        "plain types $b,$s,$i,$l,$f,$d,$c,$z,$n,$o"

    private fun branch(key: String) = when (key) {
        "plain other" -> 1
        "plain key" -> 2
        else -> 3
    }.toString()

    private fun same() = "plain literal"

    class Nested {
        val text = "plain nested"
    }

    companion object {
        const val CONST = "plain const"
    }
}
