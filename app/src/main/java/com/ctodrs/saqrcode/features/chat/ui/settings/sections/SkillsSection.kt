package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.skills.SkillRuntime
import com.ctodrs.saqrcode.core.agent.skills.SkillSource
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
internal fun SkillsSection(ui: SkillsUi) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    Column {
        ListRow(stringResource(R.string.skills_enabled), stringResource(R.string.skills_enabled_desc), icon = Lucide.Sparkles,
            trailing = { SaqrSwitch(ui.skillsEnabled, ui.onSkillsEnabled) })
        RowDivider()
        ListRow(stringResource(R.string.skills_auto), stringResource(R.string.skills_auto_desc), icon = Lucide.Search,
            trailing = { SaqrSwitch(ui.autoAttach, ui.onAutoAttach) })
        if (ui.autoAttach) {
            Column(Modifier.padding(horizontal = Sp.lg, vertical = Sp.sm), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.skills_top_n), style = Saqr.type.caption, color = c.text2)
                val opts = (SkillRuntime.MIN_TOP_N..SkillRuntime.MAX_TOP_N).toList()
                Segmented(opts.map { it.toString() }, opts.indexOf(ui.topN).coerceAtLeast(0), { ui.onTopN(opts[it]) })
            }
        }
        RowDivider()
        ListRow(
            stringResource(R.string.skills_manage),
            stringResource(R.string.skills_manage_desc, ui.installed.size, ui.installed.count { it.enabled }),
            icon = Lucide.Layers, onClick = { open = true },
            trailing = { SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text3) },
        )
    }
    if (open) SkillsSheet(ui, onDismiss = { open = false })
}

// ---------------------------------------------------------------- the manager sheet

internal fun sourceLabel(s: SkillSource) = when (s) {
    SkillSource.GALLERY -> R.string.skills_source_gallery
    SkillSource.FILE -> R.string.skills_source_file
    SkillSource.PASTE -> R.string.skills_source_paste
    SkillSource.LOCAL -> R.string.skills_source_local
}

internal fun shareText(ctx: android.content.Context, subject: String, text: String) {
    runCatching {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(android.content.Intent.createChooser(send, null))
    }
}

internal fun toastOf(ctx: android.content.Context, res: Int) =
    android.widget.Toast.makeText(ctx, res, android.widget.Toast.LENGTH_SHORT).show()
