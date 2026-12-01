package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** The small falcon + name that opens each reply, so long turns read as one speaker. */
@Composable
internal fun AssistantHeader(modifier: Modifier = Modifier) {
    Row(modifier.padding(bottom = Sp.xs).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        FalconMark(22.dp)
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.app_name), style = Saqr.type.label, color = Saqr.colors.text2)
    }
}
