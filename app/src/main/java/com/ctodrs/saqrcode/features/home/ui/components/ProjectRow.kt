package com.ctodrs.saqrcode.features.home.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.CoachSnapshot
import com.ctodrs.saqrcode.core.agent.SaqrCoach
import com.ctodrs.saqrcode.data.SaqrPack
import com.ctodrs.saqrcode.data.SaqrPackCodec
import com.ctodrs.saqrcode.data.Template
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.GlassIconButton
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.latinDigits
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.coach.ui.components.CoachCard
import com.ctodrs.saqrcode.features.coach.ui.sheets.CoachSheet
import com.ctodrs.saqrcode.features.home.presentation.ProjectCard
import com.ctodrs.saqrcode.features.home.presentation.TemplateInfo
import com.ctodrs.saqrcode.features.home.presentation.branchOf
import com.ctodrs.saqrcode.features.home.presentation.templateGallery
import com.ctodrs.saqrcode.features.home.presentation.toCard
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreatePackDialog
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreateProjectDialog
import com.ctodrs.saqrcode.shared.components.PaywallDialog

@Composable
internal fun ProjectRow(p: ProjectCard, now: Long, onOpen: () -> Unit, onDelete: () -> Unit) {
    val c = Saqr.colors
    SaqrCard(Modifier.fillMaxWidth(), onClick = onOpen, padding = PaddingValues(start = Sp.lg, end = Sp.xs, top = Sp.md, bottom = Sp.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                FileTypeIcon(p.mainFile, 24.dp)
            }
            Spacer(Modifier.width(Sp.md))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Content), color = c.text1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(Lucide.Clock, size = 12.dp, tint = c.text3)
                    Spacer(Modifier.width(4.dp))
                    Text(DateUtils.getRelativeTimeSpanString(p.modified, now, DateUtils.MINUTE_IN_MILLIS).toString().latinDigits(), style = Saqr.type.caption, color = c.text2, maxLines = 1)
                    Text("  ·  ", style = Saqr.type.caption, color = c.text3)
                    Text(stringResource(R.string.n_files, p.files.toString()), style = Saqr.type.caption, color = c.text2, maxLines = 1)
                }
                // v0.12: live card — last on-device build and the git branch, when they exist.
                if (p.lastBuild != null || p.branch != null) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        p.lastBuild?.let { b ->
                            SIcon(if (b.ok) Lucide.CircleCheck else Lucide.CircleAlert, size = 12.dp, tint = if (b.ok) c.success else c.danger)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(if (b.ok) R.string.build_last_ok else R.string.build_last_failed, DateUtils.getRelativeTimeSpanString(b.time, now, DateUtils.MINUTE_IN_MILLIS).toString().latinDigits()),
                                style = Saqr.type.caption, color = c.text2, maxLines = 1,
                            )
                        }
                        p.branch?.let { br ->
                            if (p.lastBuild != null) Text("  ·  ", style = Saqr.type.caption, color = c.text3)
                            SIcon(Lucide.GitBranch, size = 12.dp, tint = c.text3)
                            Spacer(Modifier.width(4.dp))
                            Text(br, style = Saqr.type.monoMicro, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Box(Modifier.minimumInteractiveComponentSize().size(40.dp).clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onDelete), contentAlignment = Alignment.Center) {
                SIcon(Lucide.Trash2, size = 17.dp, tint = c.text3, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}
