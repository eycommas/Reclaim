package com.flx_apps.digitaldetox

import com.flx_apps.digitaldetox.uihider.DEFAULT_UIHIDER_SCRIPTS
import com.flx_apps.digitaldetox.uihider.script.Budget
import com.flx_apps.digitaldetox.uihider.script.Builtins
import com.flx_apps.digitaldetox.uihider.script.Interpreter
import com.flx_apps.digitaldetox.uihider.script.Parser
import com.flx_apps.digitaldetox.uihider.script.RuntimeApi
import com.flx_apps.digitaldetox.uihider.script.ScriptError
import com.flx_apps.digitaldetox.uihider.script.WordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UiHiderScriptTest {
    private val logged = mutableListOf<Any?>()

    private fun run(source: String): List<Any?> {
        val budget = Budget(timeBudgetMs = 5_000L)
        val api = object : RuntimeApi {
            override fun provideGlobals(): Map<String, Any?> = emptyMap()
            override fun callFunction(name: String, args: List<Any?>, named: Map<String, Any?>): Any? =
                if (name == "log") logged.add(args.single()) else Builtins.tryCall(name, args, budget)
        }
        logged.clear()
        Interpreter(api, budget).run(Parser.parse(source))
        return logged.toList()
    }

    @Test
    fun `a broken script is an error to show, never a crash`() {
        // ends in the middle of an escape
        assertThrows(ScriptError::class.java) { Parser.parse("log(\"abc\\") }
        // each level of nesting takes stack, which must not run out
        assertThrows(ScriptError::class.java) { Parser.parse("(".repeat(20_000)) }
        assertThrows(ScriptError::class.java) { Parser.parse("x = " + "-".repeat(20_000) + "1") }
        assertThrows(ScriptError::class.java) { Parser.parse("if true { ".repeat(20_000)) }
    }

    @Test
    fun `ordinary nesting and every ready-made rule still parse`() {
        assertEquals(listOf<Any?>(3.0), run("if true { if not false { log(((((1 + 2))))) } }"))
        // one after the other is not nested, however many there are
        assertEquals(300, run("log(-(1))\n".repeat(300)).size)
        DEFAULT_UIHIDER_SCRIPTS.forEach { Parser.parse(it.source) }
    }

    @Test
    fun `contains and hasWord look into texts and lists`() {
        assertEquals(
            listOf<Any?>(true, false, true, false, true, false, false),
            run(
                """
                log(contains("sponsored", "sponsor"))
                log(contains("Sponsored", "sponsor"))
                log(contains([1, 2], 2))
                log(contains(["a"], "b"))
                log(hasWord("Hidden ART here", ["music", "art"]))
                log(hasWord("a party", "art"))
                log(hasWord(null, "art"))
                """.trimIndent()
            )
        )
    }

    @Test
    fun `words match in Turkish letter case too`() {
        assertTrue(WordMatcher(listOf("indirim")).matches("BÜYÜK İNDİRİM!"))
        assertTrue(WordMatcher(listOf("kış")).matches("KIŞ sezonu"))
        assertTrue(WordMatcher(listOf("INSTAGRAM")).matches("on instagram"))
        assertTrue(WordMatcher(listOf("instagram")).matches("INSTAGRAM"))
        assertFalse(WordMatcher(listOf("kış")).matches("kışlık"))
        assertFalse(WordMatcher(listOf("", " ")).matches("anything"))
    }
}
