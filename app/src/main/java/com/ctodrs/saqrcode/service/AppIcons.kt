package com.ctodrs.saqrcode.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** v0.1.96 · Switchable launcher icons: one enabled activity-alias per style (see AndroidManifest). */
object AppIcons {
    val STYLES = listOf("classic", "light", "desert", "night", "emerald")

    private fun component(ctx: Context, style: String) =
        ComponentName(ctx.packageName, "com.ctodrs.saqrcode.Icon" + style.replaceFirstChar { it.uppercase() })

    fun current(ctx: Context): String = STYLES.firstOrNull { st ->
        when (ctx.packageManager.getComponentEnabledSetting(component(ctx, st))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> st == "classic"
            else -> false
        }
    } ?: "classic"

    fun set(ctx: Context, style: String) {
        if (style !in STYLES) return
        val pm = ctx.packageManager
        // enable the new one first so the app always has a launcher entry
        pm.setComponentEnabledSetting(component(ctx, style), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (st in STYLES) if (st != style) {
            pm.setComponentEnabledSetting(component(ctx, st), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
