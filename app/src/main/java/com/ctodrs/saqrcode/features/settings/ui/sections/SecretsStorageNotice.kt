package com.ctodrs.saqrcode.features.settings.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** Warns when the device could not open encrypted storage, so keys are kept in plain preferences. */
@Composable
fun SecretsStorageNotice(secretsEncrypted: Boolean) {
    if (secretsEncrypted) return
    val c = Saqr.colors
    Group {
        Column(Modifier.fillMaxWidth().padding(Sp.lg).semantics(mergeDescendants = true) {}) {
            Text(stringResource(R.string.secrets_plain_title), style = Saqr.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
            Text(stringResource(R.string.secrets_plain_body), style = Saqr.type.caption, color = c.text2)
        }
    }
}
