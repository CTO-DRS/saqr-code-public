package com.ctodrs.saqrcode.features.chat.ui.bars
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** Popup list of slash commands while the input is "/…" (no space yet). */
@Composable
internal fun SlashPopup(commands: List<SlashCommand>, onPick: (SlashCommand) -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape).background(c.surface1)
            .border(1.dp, c.accent.copy(alpha = 0.35f), shape).heightIn(max = 288.dp).verticalScroll(rememberScrollState())
            .padding(vertical = Sp.xs),
    ) {
        commands.forEach { cmd ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onPick(cmd) }.padding(horizontal = Sp.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("/" + cmd.name, style = Saqr.type.mono.copy(fontWeight = FontWeight.SemiBold), color = c.accentText, maxLines = 1)
                }
                cmd.aliases.firstOrNull()?.let {
                    Spacer(Modifier.width(6.dp))
                    Text("/$it", style = Saqr.type.caption, color = c.text3, maxLines = 1)
                }
                Spacer(Modifier.width(Sp.md))
                Text(slashDescription(cmd), style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun slashDescription(cmd: SlashCommand): String = if (!cmd.builtin) cmd.template.lineSequence().first().take(80) else stringResource(when (cmd.name) {
    SlashCommands.FIX -> R.string.slash_fix
    SlashCommands.EXPLAIN -> R.string.slash_explain
    SlashCommands.LEARN -> R.string.slash_learn
    SlashCommands.TEST -> R.string.slash_test
    SlashCommands.REVIEW -> R.string.slash_review
    SlashCommands.PLAN -> R.string.slash_plan
    SlashCommands.CLEAR -> R.string.slash_clear
    SlashCommands.MODEL -> R.string.slash_model
    SlashCommands.COMMIT -> R.string.slash_commit
    SlashCommands.REFACTOR -> R.string.slash_refactor
    SlashCommands.DOCS -> R.string.slash_docs
    SlashCommands.PERF -> R.string.slash_perf
    SlashCommands.SECURE -> R.string.slash_secure
    SlashCommands.DEBUG -> R.string.slash_debug
    else -> R.string.slash_custom
})
