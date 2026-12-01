package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** One starter on the welcome screen: an icon, a short title, a hint line, and the prompt it inserts. */
internal data class Starter(val icon: ImageVector, val title: Int, val hint: Int, val prompt: Int)

internal val CHAT_STARTERS = listOf(
    Starter(Lucide.Rocket, R.string.starter_build_title, R.string.starter_build_hint, R.string.starter_build_prompt),
    Starter(Lucide.Bug, R.string.starter_fix_title, R.string.starter_fix_hint, R.string.starter_fix_prompt),
    Starter(Lucide.FileCode, R.string.starter_explain_title, R.string.starter_explain_hint, R.string.starter_explain_prompt),
    Starter(Lucide.Zap, R.string.starter_tests_title, R.string.starter_tests_hint, R.string.starter_tests_prompt),
)

/** The empty conversation: the falcon, a greeting, and a 2×2 grid of starters that fill the composer. */
@Composable
internal fun ChatWelcome(onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    Column(
        modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(horizontal = Sp.lg, vertical = Sp.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FalconMark(64.dp, glow = true)
        Spacer(Modifier.height(Sp.xl))
        Text(stringResource(R.string.agent_empty_title), style = Saqr.type.title1, color = c.text1, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Sp.sm))
        Text(stringResource(R.string.agent_empty), style = Saqr.type.bodySmall, color = c.text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Sp.xxl))
        CHAT_STARTERS.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = Sp.sm), horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                pair.forEach { s ->
                    val prompt = stringResource(s.prompt)
                    StarterCard(s, Modifier.weight(1f)) { onPick(prompt) }
                }
            }
        }
    }
}

@Composable
private fun StarterCard(s: Starter, modifier: Modifier, onClick: () -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        modifier.heightIn(min = 104.dp).clip(shape).background(c.surface1).border(1.dp, c.border, shape)
            .pressable(role = Role.Button, onClick = onClick).padding(Sp.md),
    ) {
        Column(Modifier.size(32.dp).clip(RoundedCornerShape(Radius.sm)).background(c.accentSoft), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) { SIcon(s.icon, size = 17.dp, tint = c.accentText) }
        Spacer(Modifier.height(Sp.sm))
        Text(stringResource(s.title), style = Saqr.type.label, color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(s.hint), style = Saqr.type.caption, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
