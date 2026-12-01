package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.skills.SkillIssue
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
internal fun NewSkillDialog(ui: SkillsUi, onDismiss: () -> Unit) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("general") }
    var tags by remember { mutableStateOf("") }
    var issues by remember { mutableStateOf<List<SkillIssue>>(emptyList()) }
    val valid = name.isNotBlank() && text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.Plus, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.skills_new), style = Saqr.type.title2) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                SaqrField(name, { name = it; issues = emptyList() }, label = stringResource(R.string.skills_new_name))
                SaqrField(text, { text = it; issues = emptyList() }, label = stringResource(R.string.skills_new_instructions), singleLine = false)
                SaqrField(category, { category = it; issues = emptyList() }, label = stringResource(R.string.skills_new_category), placeholder = "code-review")
                SaqrField(tags, { tags = it }, label = stringResource(R.string.skills_new_tags))
                Text(stringResource(R.string.skills_private_desc), style = Saqr.type.micro, color = c.text3)
                if (issues.isNotEmpty()) IssueList(issues)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val res = ui.onCreateLocal(name, text, category, tags.split(',', '،'))
                if (res.isEmpty()) onDismiss() else issues = res
            }) { Text(stringResource(R.string.skills_new_create), color = if (valid) c.accentText else c.text3) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
