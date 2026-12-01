package com.ctodrs.saqrcode.features.settings.ui.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** v0.1.46: the in-app user guide, one (title, body) pair per topic. Also feeds Settings search. */
internal val GUIDE_STRINGS = listOf(
    R.string.guide_1_title to R.string.guide_1_body,
    R.string.guide_2_title to R.string.guide_2_body,
    R.string.guide_3_title to R.string.guide_3_body,
    R.string.guide_4_title to R.string.guide_4_body,
    R.string.guide_5_title to R.string.guide_5_body,
    R.string.guide_6_title to R.string.guide_6_body,
)
@Composable
internal fun GuideList() {
    val c = Saqr.colors
    Column {
        GUIDE_STRINGS.forEachIndexed { i, (title, body) ->
            var open by remember { mutableStateOf(false) }
            val t = stringResource(title)
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { open = !open }
                        .padding(horizontal = Sp.lg, vertical = Sp.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t, style = Saqr.type.body.copy(fontWeight = FontWeight.Medium), color = c.text1, modifier = Modifier.weight(1f))
                    SIcon(Lucide.ChevronDown, size = 18.dp, tint = c.text3)
                }
                if (open) Text(stringResource(body), style = Saqr.type.bodySmall, color = c.text2,
                    modifier = Modifier.padding(start = Sp.lg, end = Sp.lg, bottom = Sp.md))
                if (i < GUIDE_STRINGS.lastIndex) RowDivider()
            }
        }
    }
}
