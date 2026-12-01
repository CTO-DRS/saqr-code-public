package com.ctodrs.saqrcode.services.device

import org.json.JSONObject

/**
 * v0.1.86 · Fixed-rule phone commands for the agent: open an app, set an alarm or timer, open a settings page,
 * prepare a message, dial, show directions, open a link. Each one only hands an Intent to Android. Nothing here
 * sends a message, places a call, or changes a setting by itself: the user presses the last button.
 * Pure planning lives here (testable on the JVM); starting the Intent is in [PhoneIntents].
 */
object PhoneActions {
    data class Plan(val kind: String, val summary: String, val error: String? = null) { val ok get() = error == null }

    val SETTINGS = mapOf(
        "wifi" to "android.settings.WIFI_SETTINGS", "bluetooth" to "android.settings.BLUETOOTH_SETTINGS",
        "display" to "android.settings.DISPLAY_SETTINGS", "sound" to "android.settings.SOUND_SETTINGS",
        "battery" to "android.settings.BATTERY_SAVER_SETTINGS", "location" to "android.settings.LOCATION_SOURCE_SETTINGS",
        "apps" to "android.settings.APPLICATION_SETTINGS", "accessibility" to "android.settings.ACCESSIBILITY_SETTINGS",
        "notifications" to "android.settings.APP_NOTIFICATION_SETTINGS", "airplane" to "android.settings.AIRPLANE_MODE_SETTINGS",
        "date" to "android.settings.DATE_SETTINGS", "language" to "android.settings.LOCALE_SETTINGS",
        "storage" to "android.settings.INTERNAL_STORAGE_SETTINGS", "developer" to "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
        "nfc" to "android.settings.NFC_SETTINGS", "vpn" to "android.settings.VPN_SETTINGS", "settings" to "android.settings.SETTINGS",
    )
    val ACTIONS = listOf("open_app", "alarm", "timer", "settings", "message", "dial", "maps", "web")

    private fun bad(kind: String, why: String) = Plan(kind, "", why)

    fun plan(a: JSONObject): Plan {
        val kind = a.optString("action").trim().lowercase()
        return when (kind) {
            "open_app" -> a.optString("app").trim().takeIf { it.isNotEmpty() }?.let { Plan(kind, "Open the app \"$it\"") } ?: bad(kind, "`app` is required (name or package).")
            "alarm" -> {
                val h = a.optInt("hour", -1); val m = a.optInt("minute", 0)
                if (h !in 0..23 || m !in 0..59) bad(kind, "`hour` (0-23) and `minute` (0-59) are required.")
                else Plan(kind, "Set an alarm for %02d:%02d".format(h, m) + a.optString("label").trim().takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty())
            }
            "timer" -> {
                val s = a.optInt("seconds", 0)
                if (s !in 1..86_400) bad(kind, "`seconds` must be 1 to 86400.") else Plan(kind, "Start a timer for $s seconds")
            }
            "settings" -> {
                val p = a.optString("page").trim().lowercase()
                if (p !in SETTINGS) bad(kind, "`page` must be one of: " + SETTINGS.keys.joinToString(", ")) else Plan(kind, "Open the $p settings page")
            }
            "message" -> {
                val t = a.optString("text").trim()
                if (t.isEmpty()) bad(kind, "`text` is required.")
                else Plan(kind, "Prepare a message" + a.optString("to").trim().takeIf { it.isNotEmpty() }?.let { " to $it" }.orEmpty() + " (you press send):\n" + t.take(300))
            }
            "dial" -> a.optString("number").trim().takeIf { Regex("""\+?[0-9 \-()]{3,20}""").matches(it) }?.let { Plan(kind, "Open the dialer with $it (you press call)") } ?: bad(kind, "`number` must be a phone number.")
            "maps" -> a.optString("query").trim().takeIf { it.isNotEmpty() }?.let { Plan(kind, "Show \"$it\" on the map") } ?: bad(kind, "`query` is required.")
            "web" -> a.optString("url").trim().takeIf { Regex("""https?://\S+""").matches(it) }?.let { Plan(kind, "Open $it in the browser") } ?: bad(kind, "`url` must start with http:// or https://.")
            else -> bad(kind, "`action` must be one of: " + ACTIONS.joinToString(", "))
        }
    }
}

/** v0.1.86 · Reads the screen through `uiautomator dump` (needs Shizuku) and keeps only what a person can read or tap. */
object ScreenReader {
    const val COMMAND = "uiautomator dump /dev/tty"
    private val nodeRe = Regex("""<node\b[^>]*>""")
    private fun attr(n: String, k: String) = Regex("""\b$k="([^"]*)"""").find(n)?.groupValues?.get(1)
        ?.replace("&quot;", "\"")?.replace("&lt;", "<")?.replace("&gt;", ">")?.replace("&amp;", "&")?.replace("&#10;", " ")?.trim().orEmpty()

    fun parse(xml: String, max: Int = 80): String {
        val lines = LinkedHashSet<String>()
        nodeRe.findAll(xml).forEach { m ->
            val n = m.value
            val text = attr(n, "text").ifEmpty { attr(n, "content-desc") }
            if (text.isEmpty()) return@forEach
            val tags = buildList {
                if (attr(n, "clickable") == "true") add("tap")
                if (attr(n, "class").endsWith("EditText")) add("input")
                if (attr(n, "password") == "true") add("password")
            }
            // never echo a password field's contents
            val shown = if ("password" in tags) "(hidden)" else text.take(160)
            lines += (if (tags.isEmpty()) "" else "[" + tags.joinToString(",") + "] ") + shown
        }
        if (lines.isEmpty()) return "No readable text on screen (or the dump failed)."
        val all = lines.toList()
        return all.take(max).joinToString("\n") + if (all.size > max) "\n… (${all.size - max} more)" else ""
    }
}
