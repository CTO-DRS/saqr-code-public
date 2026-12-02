package com.ctodrs.saqrcode.features.home.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.home.domain.ShowcaseKind
import com.ctodrs.saqrcode.navigation.AppNav

/** v0.1.96 «مشاريع الصقر» · Finished work at a glance; «اطلب تعديل» sends a change straight to Saqr Code. */
@Composable
fun ProjectsShowcase(onOpen: (String) -> Unit, onAskChat: () -> Unit) {
    val c = Saqr.colors
    val app = SaqrApp.instance
    val projects = remember { app.projects.list() }
    var editing by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
        contentPadding = PaddingValues(start = Sp.lg, end = Sp.lg, top = Sp.lg, bottom = Sp.lg + LocalShellBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Sp.md),
    ) {
        item {
            Text(stringResource(R.string.shell_projects), style = Saqr.type.display, color = c.text1)
            Text(stringResource(R.string.showcase_sub), style = Saqr.type.bodySmall, color = c.text2)
        }
        if (projects.isEmpty()) item {
            SaqrCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                    Text(stringResource(R.string.showcase_empty), style = Saqr.type.body, color = c.text2)
                    SaqrButton(stringResource(R.string.showcase_ask_chat), onAskChat, icon = Lucide.Sparkles)
                }
            }
        }
        items(projects, key = { it.name }) { p ->
            val kind = remember(p.name) { ShowcaseKind.of(p.dir) }
            val build = remember(p.name) { app.builds.last(p.name) }
            SaqrCard(Modifier.fillMaxWidth(), padding = PaddingValues(Sp.lg)) {
                Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                            SIcon(Lucide.FolderOpen, size = 20.dp, tint = c.accentText)
                        }
                        Spacer(Modifier.width(Sp.md))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(kind.label + " · " + DateUtils.getRelativeTimeSpanString(p.modified).toString(),
                                style = Saqr.type.caption, color = c.text3, maxLines = 1)
                        }
                        build?.let { b ->
                            Text(stringResource(if (b.ok) R.string.showcase_built else R.string.showcase_build_failed),
                                style = Saqr.type.caption, color = if (b.ok) c.success else c.danger)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                        SaqrButton(stringResource(R.string.showcase_open), { onOpen(p.name) }, Modifier.weight(1f), icon = Lucide.CodeXml,
                            variant = ButtonVariant.Secondary, size = ButtonSize.Small)
                        SaqrButton(stringResource(R.string.showcase_request), { editing = p.name }, Modifier.weight(1f), icon = Lucide.Pencil,
                            size = ButtonSize.Small)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(Sp.xl)) }
    }
    editing?.let { name ->
        var text by remember(name) { mutableStateOf("") }
        SaqrSheet(onDismiss = { editing = null }) {
            Text(stringResource(R.string.showcase_request_title, name), style = Saqr.type.title2, color = c.text1)
            Spacer(Modifier.height(Sp.md))
            SaqrField(text, { text = it }, placeholder = stringResource(R.string.showcase_request_hint), singleLine = false)
            Spacer(Modifier.height(Sp.md))
            SaqrButton(stringResource(R.string.showcase_send), {
                if (text.isNotBlank()) {
                    AppNav.queuePrompt(name, text.trim())
                    editing = null
                    onOpen(name)
                }
            }, Modifier.fillMaxWidth(), icon = Lucide.Rocket, enabled = text.isNotBlank())
        }
    }
}
