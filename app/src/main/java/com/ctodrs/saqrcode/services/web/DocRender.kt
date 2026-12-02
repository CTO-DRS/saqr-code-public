package com.ctodrs.saqrcode.services.web

/**
 * v0.1.92 «ملفات جاهزة» · Markdown → a complete, styled, self-contained HTML page (RTL-aware), used by the
 * `make_document` tool for HTML pages and as the source the PDF is printed from. Pure, unit-tested.
 * Supports headings, paragraphs, bold/italic, inline code, fenced code, links, images, quotes,
 * bullet/numbered lists, horizontal rules and pipe tables.
 */
object DocRender {

    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun safeUrl(u: String): String = u.trim().let { if (it.startsWith("http://") || it.startsWith("https://") || it.startsWith("#") || (!it.contains(":") && !it.startsWith("//"))) it else "#" }

    fun inline(raw: String): String {
        val codes = ArrayList<String>()
        var s = Regex("`([^`]+)`").replace(raw) { codes += it.groupValues[1]; "\u0000${codes.size - 1}\u0000" }
        s = esc(s)
        s = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)\\)").replace(s) { "<img alt=\"${it.groupValues[1]}\" src=\"${safeUrl(it.groupValues[2])}\">" }
        s = Regex("\\[([^\\]]+)]\\(([^)\\s]+)\\)").replace(s) { "<a href=\"${safeUrl(it.groupValues[2])}\">${it.groupValues[1]}</a>" }
        s = Regex("\\*\\*(.+?)\\*\\*").replace(s) { "<strong>${it.groupValues[1]}</strong>" }
        s = Regex("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])").replace(s) { "<em>${it.groupValues[1]}</em>" }
        return Regex("\u0000(\\d+)\u0000").replace(s) { "<code>${esc(codes[it.groupValues[1].toInt()])}</code>" }
    }

    fun body(md: String): String {
        val out = StringBuilder()
        val lines = md.replace("\r\n", "\n").split('\n')
        var i = 0
        val para = ArrayList<String>()
        fun flush() { if (para.isNotEmpty()) { out.append("<p>").append(inline(para.joinToString(" "))).append("</p>\n"); para.clear() } }
        while (i < lines.size) {
            val l = lines[i]; val t = l.trim()
            when {
                t.startsWith("```") -> {
                    flush(); val lang = t.removePrefix("```").trim(); val code = ArrayList<String>(); i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) { code += lines[i]; i++ }
                    out.append("<pre dir=\"ltr\"><code").append(if (lang.isNotEmpty()) " class=\"lang-${esc(lang)}\"" else "").append('>')
                        .append(esc(code.joinToString("\n"))).append("</code></pre>\n")
                }
                t.isEmpty() -> flush()
                Regex("^#{1,6}\\s").containsMatchIn(t) -> { flush(); val n = t.takeWhile { it == '#' }.length; out.append("<h$n>").append(inline(t.drop(n).trim())).append("</h$n>\n") }
                Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(t) -> { flush(); out.append("<hr>\n") }
                t.startsWith(">") -> {
                    flush(); val q = ArrayList<String>()
                    while (i < lines.size && lines[i].trim().startsWith(">")) { q += lines[i].trim().removePrefix(">").trim(); i++ }
                    out.append("<blockquote>").append(inline(q.joinToString(" "))).append("</blockquote>\n"); continue
                }
                t.startsWith("|") && i + 1 < lines.size && Regex("^\\|?\\s*:?-{2,}").containsMatchIn(lines[i + 1].trim()) -> {
                    flush()
                    fun cells(s: String) = s.trim().trim('|').split('|').map { it.trim() }
                    out.append("<table><thead><tr>").append(cells(t).joinToString("") { "<th>${inline(it)}</th>" }).append("</tr></thead><tbody>\n")
                    i += 2
                    while (i < lines.size && lines[i].trim().startsWith("|")) { out.append("<tr>").append(cells(lines[i]).joinToString("") { "<td>${inline(it)}</td>" }).append("</tr>\n"); i++ }
                    out.append("</tbody></table>\n"); continue
                }
                Regex("^([-*+]|\\d+[.)])\\s+").containsMatchIn(t) -> {
                    flush(); val ordered = t.first().isDigit(); val tag = if (ordered) "ol" else "ul"
                    out.append("<$tag>\n")
                    while (i < lines.size && Regex("^([-*+]|\\d+[.)])\\s+").containsMatchIn(lines[i].trim())) {
                        out.append("<li>").append(inline(lines[i].trim().replaceFirst(Regex("^([-*+]|\\d+[.)])\\s+"), ""))).append("</li>\n"); i++
                    }
                    out.append("</$tag>\n"); continue
                }
                else -> para += t
            }
            i++
        }
        flush()
        return out.toString()
    }

    /** True when most letters are Arabic script, so the page reads right-to-left. */
    fun isRtl(text: String): Boolean {
        var ar = 0; var lat = 0
        for (c in text) { if (c in '\u0600'..'\u06FF') ar++ else if (c.isLetter()) lat++ }
        return ar > lat
    }

    fun page(title: String, md: String): String {
        val rtl = isRtl(title + md)
        return """<!doctype html>
<html lang="${if (rtl) "ar" else "en"}" dir="${if (rtl) "rtl" else "ltr"}"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(title)}</title>
<style>
:root{--ink:#17191d;--muted:#5b616b;--line:#e3e5e8;--accent:#0f8f7f;--code:#f4f5f7}
*{box-sizing:border-box}body{margin:0;background:#fff;color:var(--ink);font:16px/1.7 "Segoe UI","Noto Sans Arabic","Noto Sans",system-ui,sans-serif}
main{max-width:820px;margin:0 auto;padding:48px 32px}
h1{font-size:2em;line-height:1.25;margin:0 0 .6em;border-bottom:3px solid var(--accent);padding-bottom:.3em}
h2{font-size:1.45em;margin:1.6em 0 .5em}h3{font-size:1.2em;margin:1.3em 0 .4em}
p,ul,ol,table,pre,blockquote{margin:0 0 1em}a{color:var(--accent)}img{max-width:100%}
code{background:var(--code);padding:.1em .35em;border-radius:4px;font:.9em ui-monospace,"JetBrains Mono",monospace}
pre{background:var(--code);padding:14px 16px;border-radius:8px;overflow:auto}pre code{padding:0;background:none}
blockquote{border-inline-start:4px solid var(--accent);padding:.2em 1em;color:var(--muted);background:#f8faf9}
table{border-collapse:collapse;width:100%}th,td{border:1px solid var(--line);padding:8px 10px;text-align:start}th{background:#f6f7f8}
hr{border:0;border-top:1px solid var(--line);margin:2em 0}
@media print{main{padding:0}a{color:inherit}}
</style></head><body><main>
<h1>${inline(title)}</h1>
${body(md)}</main></body></html>
"""
    }
}
