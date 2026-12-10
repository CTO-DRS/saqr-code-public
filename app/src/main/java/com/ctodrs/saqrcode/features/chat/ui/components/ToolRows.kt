package com.ctodrs.saqrcode.features.chat.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.Diff
import com.ctodrs.saqrcode.core.agent.FileChange
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.designsystem.components.DiffChip
import com.ctodrs.saqrcode.designsystem.components.Status
import com.ctodrs.saqrcode.designsystem.components.StatusIcon
import com.ctodrs.saqrcode.designsystem.components.shimmer
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.FolderIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Motion
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.formatDuration

/**
 * The thinking line: one soft pulsing accent dot with a halo, then the current step (or "Thinking…"
 * when no step is known). [step] is optional so existing callers keep working unchanged.
 */
@Composable
fun WorkingRow(modifier: Modifier = Modifier, step: String? = null) {
    val c = Saqr.colors
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(900, easing = Motion.standard), RepeatMode.Reverse), label = "dot")
    Row(modifier.padding(vertical = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(18.dp).alpha(a * 0.22f).clip(CircleShape).background(c.accent))
            Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(c.accent))
        }
        Spacer(Modifier.width(Sp.sm + 2.dp))
        Text(step ?: stringResource(R.string.thinking), style = Saqr.type.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.text2,
            modifier = Modifier.shimmer(), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- tool rows
/** One compact, expandable row: icon · label · chips · duration · status · chevron. */
@Composable
internal fun CompactRow(
    leading: @Composable () -> Unit,
    title: @Composable () -> Unit,
    durationMs: Long,
    status: Status,
    expandable: Boolean,
    details: @Composable () -> Unit,
) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(Motion.base, easing = Motion.emphasized), label = "chev")
    Column(Modifier.fillMaxWidth().animateContentSize(tween(Motion.base, easing = Motion.emphasized))) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(Radius.sm))
                .clickable(enabled = expandable) { open = !open }.padding(horizontal = 2.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { leading() }
            Spacer(Modifier.width(Sp.md))
            Box(Modifier.weight(1f)) { title() }
            Spacer(Modifier.width(Sp.sm))
            val d = formatDuration(durationMs)
            if (d.isNotEmpty() && status != Status.RUNNING) {
                Text(d, style = Saqr.type.caption, color = c.text3, maxLines = 1)
                Spacer(Modifier.width(Sp.sm))
            }
            StatusIcon(status, 20.dp)
            Spacer(Modifier.width(Sp.sm))
            SIcon(Lucide.ChevronDown, Modifier.rotate(rot), size = 18.dp, tint = if (expandable) c.text3 else Color.Transparent)
        }
        AnimatedVisibility(open, enter = expandVertically(tween(Motion.base)) + fadeIn(), exit = shrinkVertically(tween(Motion.base)) + fadeOut()) {
            Box(Modifier.padding(start = 34.dp, bottom = Sp.sm, top = 2.dp)) { details() }
        }
    }
}

/** "Tafqit.java (Edited) +5 −5" — filename stays LTR inside RTL rows. */
@Composable
internal fun FileTitle(name: String, action: String, added: Int? = null, removed: Int? = null) {
    val c = Saqr.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Ltr), color = c.text1,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Text("($action)", style = Saqr.type.caption, color = c.text3, maxLines = 1)
        if ((added ?: 0) > 0 || (removed ?: 0) > 0) { Spacer(Modifier.width(Sp.sm)); DiffChip(added, removed) }
    }
}

@Composable
internal fun LabeledMono(label: String, value: String) {
    val c = Saqr.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(value, style = Saqr.type.monoSmall, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ToolRow(item: ChatItem.Tool) {
    val c = Saqr.colors
    val status = when { item.result == null -> Status.RUNNING; item.ok -> Status.OK; else -> Status.ERROR }
    val fileName = item.summary.substringAfterLast('/')
    CompactRow(
        leading = {
            when (item.name) {
                Tools.READ -> FileTypeIcon(fileName, 20.dp)
                Tools.LIST -> FolderIcon(open = false, size = 20.dp)
                Tools.RUN -> SIcon(Lucide.SquareTerminal, size = 20.dp, tint = c.info)
                Tools.SEARCH -> SIcon(Lucide.Search, size = 19.dp, tint = c.info)
                else -> SIcon(Lucide.Bot, size = 20.dp, tint = c.text2)
            }
        },
        title = {
            when (item.name) {
                Tools.READ -> FileTitle(fileName.ifBlank { item.summary }, stringResource(R.string.act_read))
                Tools.LIST -> FileTitle(item.summary.ifBlank { "." }, stringResource(R.string.act_listed))
                Tools.RUN -> LabeledMono(stringResource(R.string.tool_terminal), item.summary)
                Tools.SEARCH -> LabeledMono(stringResource(R.string.tool_search), item.summary)
                else -> LabeledMono(item.name, item.summary)
            }
        },
        durationMs = item.durationMs, status = status, expandable = item.result != null,
    ) {
        val r = item.result ?: ""
        if (item.name == Tools.RUN) OutputBox(r.removePrefix("[exit 0]\n"), command = item.summary)
        else OutputBox(r.lines().take(400).joinToString("\n"))
    }
}

@Composable
fun ChangeRow(ch: FileChange, applied: Boolean, durationMs: Long) {
    val diff = remember(ch) { Diff.lines(ch.before ?: "", ch.after ?: "") }
    val (add, del) = remember(diff) { Diff.stats(diff) }
    val action = stringResource(when { ch.isDelete -> R.string.act_deleted; ch.isNew -> R.string.act_wrote; else -> R.string.act_edited })
    CompactRow(
        leading = { FileTypeIcon(ch.path.substringAfterLast('/'), 20.dp) },
        title = { FileTitle(ch.path.substringAfterLast('/'), action, add, del) },
        durationMs = durationMs, status = if (applied) Status.OK else Status.ERROR, expandable = true,
    ) { DiffView(diff) }
}

@Composable
fun DiffView(diff: List<Diff.Line>) {
    val c = Saqr.colors
    val compact = remember(diff) { Diff.compact(diff).take(500) }
    val shape = RoundedCornerShape(Radius.sm)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth().clip(shape).background(c.codeBg).border(1.dp, c.border, shape)) {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                compact.forEach { l ->
                    if (l == null) Text("   ⋯", style = Saqr.type.monoSmall, color = c.text3)
                    else {
                        val (prefix, bg, fg) = when (l.kind) {
                            Diff.Kind.ADD -> Triple("+ ", c.diffAddBg, c.diffAdd)
                            Diff.Kind.DEL -> Triple("− ", c.diffDelBg, c.diffDel)
                            Diff.Kind.SAME -> Triple("  ", Color.Transparent, c.text3)
                        }
                        Row(Modifier.background(bg).widthIn(min = 600.dp).padding(horizontal = Sp.sm)) {
                            Text(prefix, style = Saqr.type.monoSmall, color = fg)
                            Text(l.text, style = Saqr.type.monoSmall, color = if (l.kind == Diff.Kind.SAME) c.text2 else c.text1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PendingChangeRow(ch: FileChange) {
    val diff = remember(ch) { Diff.lines(ch.before ?: "", ch.after ?: "") }
    val (add, del) = remember(diff) { Diff.stats(diff) }
    val action = stringResource(when { ch.isDelete -> R.string.act_deleted; ch.isNew -> R.string.act_wrote; else -> R.string.act_edited })
    CompactRow(
        leading = { FileTypeIcon(ch.path.substringAfterLast('/'), 20.dp) },
        title = { FileTitle(ch.path, action, add, del) },
        durationMs = -1, status = Status.PENDING, expandable = true,
    ) { DiffView(diff) }
}
