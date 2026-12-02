package com.ctodrs.saqrcode.services.web

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** v0.1.92 · Pure helpers for [AgentBrowser]: the page snapshot script, actions, and how a page reads as text. */
object BrowserPage {

    /** Collects the title, url, visible text and up to 80 visible interactive elements (numbered via data-saqr-i). */
    const val SNAPSHOT_JS = """(function(){
var sel='a[href],button,input:not([type=hidden]),textarea,select,[role=button],[role=link],[onclick]';
var els=[].slice.call(document.querySelectorAll(sel));var out=[];var n=0;
els.forEach(function(e){var r=e.getBoundingClientRect();if(r.width<1||r.height<1||n>=80)return;
e.setAttribute('data-saqr-i',n);
var label=(e.innerText||e.value||e.getAttribute('aria-label')||e.getAttribute('placeholder')||e.getAttribute('title')||e.getAttribute('name')||'').trim().replace(/\s+/g,' ').slice(0,80);
out.push({i:n,tag:e.tagName.toLowerCase(),type:(e.getAttribute('type')||''),label:label,href:(e.getAttribute('href')||'').slice(0,120)});n++;});
return JSON.stringify({title:document.title,url:location.href,text:(document.body?document.body.innerText:'').replace(/\n{3,}/g,'\n\n').slice(0,20000),elements:out});})()"""

    fun clickJs(i: Int) = "(function(){var e=document.querySelector('[data-saqr-i=\"$i\"]');if(!e)return 'missing';e.scrollIntoView({block:'center'});e.click();return 'ok';})()"

    fun typeJs(i: Int, text: String, submit: Boolean): String {
        val t = JSONObject.quote(text)
        return "(function(){var e=document.querySelector('[data-saqr-i=\"$i\"]');if(!e)return 'missing';" +
            "if((e.getAttribute('type')||'').toLowerCase()=='password')return 'password';" +
            "e.focus();var s=Object.getOwnPropertyDescriptor(e.__proto__,'value');if(s&&s.set)s.set.call(e,$t);else e.value=$t;" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));" +
            (if (submit) "if(e.form){if(e.form.requestSubmit)e.form.requestSubmit();else e.form.submit();}else{e.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',keyCode:13,bubbles:true}));}" else "") +
            "return 'ok';})()"
    }

    fun scrollJs(direction: String) = if (direction.lowercase() == "up") "window.scrollBy(0,-window.innerHeight*0.8)" else "window.scrollBy(0,window.innerHeight*0.8)"

    /** "example.com/x" → "https://example.com/x"; null when it is not a web address. */
    fun normalizeUrl(raw: String): String? {
        val u = raw.trim()
        if (u.isEmpty() || u.contains(' ')) return null
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        if (u.contains("://")) return null
        return if (u.contains('.')) "https://$u" else null
    }

    /** The evaluateJavascript result (a JSON string literal) → the text the agent reads. */
    fun render(jsResult: String, maxChars: Int = 6_000): String {
        val raw = runCatching { JSONTokener(jsResult).nextValue() as? String }.getOrNull() ?: return "Error: could not read the page."
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return "Error: could not read the page."
        val els = o.optJSONArray("elements") ?: JSONArray()
        return buildString {
            append("Title: ").append(o.optString("title")).append('\n')
            append("URL: ").append(o.optString("url")).append("\n\n")
            val text = o.optString("text").trim()
            append(if (text.length > maxChars) text.take(maxChars) + "\n…(page text cut; scroll or read again for more)" else text.ifEmpty { "(no visible text)" })
            if (els.length() > 0) {
                append("\n\nInteractive elements (use index with click/type):\n")
                for (k in 0 until els.length()) {
                    val e = els.getJSONObject(k)
                    append('[').append(e.optInt("i")).append("] ").append(e.optString("tag"))
                    e.optString("type").takeIf { it.isNotBlank() }?.let { append('(').append(it).append(')') }
                    append(' ').append(e.optString("label").ifBlank { e.optString("href") }).append('\n')
                }
            }
        }.trimEnd()
    }
}
