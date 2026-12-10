package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.components.SaqrMascot
import com.ctodrs.saqrcode.designsystem.components.shimmer
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/**
 * The sky-design full-screen working state: the falcon mascot centered over the sky canvas with a
 * shimmering status line. Shown on the very first turn while the agent starts (the "creating your
 * project" moment); it disappears as soon as the reply begins streaming.
 */
@Composable
internal fun SkyWorkingOverlay(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(Sp.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SaqrMascot(160.dp)
        Spacer(Modifier.height(Sp.xl))
        Text(text, style = Saqr.type.body, color = Saqr.colors.text2, textAlign = TextAlign.Center, modifier = Modifier.shimmer())
    }
}
