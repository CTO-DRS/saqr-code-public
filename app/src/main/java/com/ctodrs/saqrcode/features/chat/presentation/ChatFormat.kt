package com.ctodrs.saqrcode.features.chat.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import java.util.Locale

@Composable
fun formatDuration(ms: Long): String {
    if (ms < 0) return ""
    val s = ms / 1000.0
    return when {
        s < 10 -> stringResource(R.string.dur_seconds, String.format(Locale.US, "%.1f", s).removeSuffix(".0"))
        s < 60 -> stringResource(R.string.dur_seconds, s.toInt().toString())
        else -> stringResource(R.string.dur_minutes, (s / 60).toInt().toString(), (s % 60).toInt().toString())
    }
}
fun formatTokens(n: Long): String = formatTokens(n.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
/** "$0.42", "<$0.01" for tiny non-zero amounts. */
fun formatUsd(v: Double): String = when {
    v > 0 && v < 0.01 -> "<$0.01"
    v >= 1000 -> String.format(Locale.US, "$%,.0f", v)
    else -> String.format(Locale.US, "$%.2f", v)
}
/**
 * Keeps "$8.60" / "86%" in one piece inside Arabic sentences: after an Arabic letter, digits
 * become Arabic numbers and the "$" / "%" drift to the other side; an LRM before them prevents it.
 */
fun ltr(s: String) = "\u200E" + s + "\u200E"
fun formatTokens(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0).replace(".0M", "M")
    n >= 1000 -> String.format(Locale.US, "%.1fk", n / 1000.0).replace(".0k", "k")
    else -> n.toString()
}
