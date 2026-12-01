package com.ctodrs.saqrcode.features.ide.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.GlassIconButton
import com.ctodrs.saqrcode.designsystem.components.GlassPill
import com.ctodrs.saqrcode.designsystem.components.PillIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.ui.bars.paneMeta

@Composable
fun IdeDrawer(
    projectName: String, current: Int, onPane: (Int) -> Unit, onNewChat: () -> Unit, onRestore: () -> Unit,
    onSettings: () -> Unit, onProjects: () -> Unit, onSessions: () -> Unit = {}, onCloud: () -> Unit = {},
) {
    val c = Saqr.colors
    ModalDrawerSheet(
        drawerContainerColor = c.surface1, drawerContentColor = c.text1,
        drawerShape = RoundedCornerShape(topEnd = Radius.xl, bottomEnd = Radius.xl),
        modifier = Modifier.widthIn(max = 316.dp),
    ) {
        Column(Modifier.fillMaxHeight().statusBarsPadding().padding(Sp.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FalconMark(44.dp)
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f)) {
                    Text(projectName, style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.app_name), style = Saqr.type.caption, color = c.text3)
                }
            }
            Spacer(Modifier.height(Sp.xl))
            DrawerAction(Lucide.MessageSquarePlus, stringResource(R.string.clear_chat), onNewChat, highlight = true)
            Spacer(Modifier.height(Sp.lg))
            Text(stringResource(R.string.workspace), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.md, vertical = Sp.xs))
            listOf(Pane.AGENT, Pane.FILES, Pane.TERMINAL, Pane.GIT, Pane.PREVIEW, Pane.BUILD).forEach { p ->
                val (icon, label) = paneMeta(p)
                DrawerItem(icon, stringResource(label), selected = current == p) { onPane(p) }
            }
            Spacer(Modifier.height(Sp.lg))
            Text(stringResource(R.string.more), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.md, vertical = Sp.xs))
            DrawerItem(Lucide.CloudUpload, stringResource(R.string.cat_cloud), false, onCloud)
            DrawerItem(Lucide.MessagesSquare, stringResource(R.string.sessions), false, onSessions)
            DrawerItem(Lucide.History, stringResource(R.string.checkpoints), false, onRestore)
            DrawerItem(Lucide.Settings, stringResource(R.string.settings), false, onSettings)
            Spacer(Modifier.weight(1f))
            DrawerItem(Lucide.House, stringResource(R.string.all_projects), false, onProjects)
        }
    }
}
@Composable
private fun DrawerAction(icon: ImageVector, label: String, onClick: () -> Unit, highlight: Boolean) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(if (highlight) c.accentSoft else c.surface2)
            .border(1.dp, if (highlight) c.accent.copy(alpha = 0.35f) else c.border, RoundedCornerShape(Radius.md))
            .clickable(onClick = onClick).padding(horizontal = Sp.md, vertical = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 19.dp, tint = c.accentText)
        Spacer(Modifier.width(Sp.md))
        Text(label, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
    }
}
@Composable
private fun DrawerItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(Radius.sm))
            .background(if (selected) c.surface3 else Color.Transparent).clickable(onClick = onClick).padding(horizontal = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 19.dp, tint = if (selected) c.accentText else c.text2)
        Spacer(Modifier.width(Sp.md))
        Text(label, style = Saqr.type.label, color = if (selected) c.text1 else c.text2, modifier = Modifier.weight(1f))
        if (selected) Box(Modifier.size(6.dp).clip(CircleShape).background(c.accent))
    }
}
