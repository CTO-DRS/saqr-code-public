package com.ctodrs.saqrcode.features.settings.ui.sections

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.data.CrashLog
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** The last crash report, if any, with Share and Clear. Shows nothing when there is no report. */
@Composable
fun CrashReportSection() {
    val c = Saqr.colors
    val ctx = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.latest(ctx)) }
    val report = crash ?: return
    Group {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(Sp.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.crash_title), style = Saqr.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                Text(stringResource(R.string.crash_body), style = Saqr.type.caption, color = c.text2)
            }
            Text(stringResource(R.string.crash_share), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accentText,
                modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Saqr Code crash report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }.padding(horizontal = Sp.sm, vertical = Sp.md))
            Text(stringResource(R.string.crash_clear), style = Saqr.type.caption, color = c.text3,
                modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                    CrashLog.clear(ctx); crash = null
                }.padding(horizontal = Sp.sm, vertical = Sp.md))
        }
    }
}
