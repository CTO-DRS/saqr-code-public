package com.ctodrs.saqrcode.services.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import org.json.JSONObject

/** v0.1.86 · Starts the Intent a [PhoneActions] plan describes. The app must be in front for Android to allow it. */
object PhoneIntents {
    fun start(ctx: Context, a: JSONObject): String {
        val plan = PhoneActions.plan(a)
        if (!plan.ok) return "Error: " + plan.error
        val i: Intent = when (plan.kind) {
            "open_app" -> launch(ctx, a.optString("app").trim()) ?: return "Error: no installed app matches \"" + a.optString("app") + "\"."
            "alarm" -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.optInt("hour")).putExtra(AlarmClock.EXTRA_MINUTES, a.optInt("minute", 0))
                .putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label")).putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            "timer" -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.optInt("seconds")).putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label"))
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            "settings" -> Intent(PhoneActions.SETTINGS.getValue(a.optString("page").trim().lowercase()))
            "message" -> {
                val to = a.optString("to").trim().filter { it.isDigit() || it == '+' }
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$to")).putExtra("sms_body", a.optString("text"))
            }
            "dial" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(a.optString("number").trim())))
            "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(a.optString("query").trim())))
            "web" -> Intent(Intent.ACTION_VIEW, Uri.parse(a.optString("url").trim()))
            else -> return "Error: unsupported action."
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { ctx.startActivity(i); "Started: " + plan.summary + ". The user finishes it on screen." }
        catch (e: Exception) { "Error: Android refused (" + (e.message ?: e.javaClass.simpleName).take(120) + "). Saqr must be in front, and a matching app must be installed." }
    }

    private fun launch(ctx: Context, app: String): Intent? {
        val pm = ctx.packageManager
        pm.getLaunchIntentForPackage(app)?.let { return it }
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val hit = pm.queryIntentActivities(main, 0).firstOrNull { it.loadLabel(pm).toString().equals(app, ignoreCase = true) }
            ?: pm.queryIntentActivities(main, 0).firstOrNull { it.loadLabel(pm).toString().contains(app, ignoreCase = true) }
        return hit?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
    }
}
