package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.SymbolOutline
import com.ctodrs.saqrcode.core.agent.Tools
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * v0.1.88 · SymbolOutline: declarations with line numbers for Kotlin/Java, Python and JS/TS, and the
 * truncated read_file result carries the outline so the agent can pick start_line/end_line.
 */
class V0187OutlineTest {
    @Test fun `kotlin outline finds declarations with line numbers`() {
        val lines = listOf("package x", "", "class Foo {", "    fun bar() {}", "}", "", "object Baz", "", "internal suspend fun qux() {}")
        val o = SymbolOutline.outline("Foo.kt", lines)
        assertTrue(o.joinToString(), o.any { it.contains("3| class Foo") })
        assertTrue(o.joinToString(), o.any { it.contains("4| fun bar") })
        assertTrue(o.joinToString(), o.any { it.contains("7| object Baz") })
        assertTrue(o.joinToString(), o.any { it.contains("9| fun qux") })
    }

    @Test fun `python and js outlines`() {
        assertTrue(SymbolOutline.outline("a.py", listOf("def main():", "class App:", "    async def run(self):")).let {
            it.any { e -> e.contains("1| def main") } && it.any { e -> e.contains("2| class App") } && it.any { e -> e.contains("3| def run") }
        })
        assertTrue(SymbolOutline.outline("a.js", listOf("export function go() {", "const helper = async () => {")).let {
            it.any { e -> e.contains("1| function go") } && it.any { e -> e.contains("2| const helper") }
        })
    }

    @Test fun `non-code files and non-declarations produce no outline`() {
        assertTrue(SymbolOutline.outline("README.md", listOf("# Title", "some text")).isEmpty())
        assertTrue(SymbolOutline.outline("A.kt", listOf("val x = 1", "if (x) {", "    println(x)", "}")).isEmpty())
    }

    @Test fun `outline is capped with a more-symbols tail`() {
        val lines = (1..100).map { "fun f$it() {}" }
        val o = SymbolOutline.outline("big.kt", lines, max = 10)
        assertTrue(o.size == 11 && o.last().contains("90 more symbols"))
    }

    @Test fun `truncated read_file appends the symbol outline`() {
        val dir = Files.createTempDirectory("saqr-outline").toFile()
        val code = buildString {
            appendLine("package big")
            (1..80).forEach { appendLine("class C$it { fun m$it() = $it } // ${"x".repeat(200)}") }
        }
        File(dir, "big.kt").writeText(code)
        val out = Tools.readFile(dir, "big.kt", null, null, maxChars = 2_000)
        assertTrue(out, out.contains("…[truncated; use start_line/end_line]"))
        assertTrue(out, out.contains("Symbols (line| declaration):"))
        assertTrue(out, out.contains("class C1"))
    }

    @Test fun `small read_file has no outline`() {
        val dir = Files.createTempDirectory("saqr-outline-small").toFile()
        File(dir, "small.kt").writeText("package s\nclass Tiny\n")
        val out = Tools.readFile(dir, "small.kt", null, null)
        assertFalse(out, out.contains("Symbols ("))
        assertFalse(out, out.contains("truncated"))
    }
}
