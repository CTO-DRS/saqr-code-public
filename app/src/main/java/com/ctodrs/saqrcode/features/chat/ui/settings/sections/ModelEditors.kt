package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.presentation.ltr

/** v0.7 team mode: the reviewer model id (blank = the coder's model). */
@Composable
internal fun ReviewModelEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    var text by remember(ui.reviewModel) { mutableStateOf(ui.reviewModel) }
    val savedText = stringResource(R.string.saved)
    var status by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        LabeledIcon(Lucide.ShieldCheck, stringResource(R.string.review_model))
        Text(stringResource(R.string.review_model_desc), style = Saqr.type.caption, color = c.text3)
        ModelPickerField(text, { text = it; status = null }, ui.suggestedModels, onSave = { ui.onReviewModel(text); status = savedText })
        status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }
    }
}
/** v0.8 team mode: the planner model id (blank = the coder's model). */
@Composable
internal fun PlannerModelEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    var text by remember(ui.plannerModel) { mutableStateOf(ui.plannerModel) }
    val savedText = stringResource(R.string.saved)
    var status by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        LabeledIcon(Lucide.ListTree, stringResource(R.string.planner_model))
        Text(stringResource(R.string.planner_model_desc), style = Saqr.type.caption, color = c.text3)
        ModelPickerField(text, { text = it; status = null }, ui.suggestedModels, onSave = { ui.onPlannerModel(text); status = savedText })
        status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }
    }
}
/**
 * v0.9: free-text model field with a suggestions menu from the active provider, shared by the
 * reviewer and planner editors (per-provider pickers instead of typing ids blind).
 */
@Composable
private fun ModelPickerField(value: String, onChange: (String) -> Unit, suggestions: List<String>, onSave: () -> Unit) {
    val c = Saqr.colors
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            SaqrField(value, onChange, label = stringResource(R.string.model),
                placeholder = "claude-haiku-4-5 / gemini-2.5-flash", mono = true, trailing = {
                    Box(Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).clickable(role = Role.Button, enabled = suggestions.isNotEmpty()) { menu = true }, contentAlignment = Alignment.Center) {
                        SIcon(Lucide.ChevronDown, size = 16.dp)
                    }
                })
            DropdownMenu(menu, { menu = false }, Modifier.heightIn(max = 360.dp).background(c.surface2)) {
                suggestions.forEach { m -> DropdownMenuItem(text = { Text(m, style = Saqr.type.monoSmall, color = c.text1) }, onClick = { onChange(m); menu = false }) }
            }
        }
        Spacer(Modifier.width(Sp.sm))
        SaqrButton(stringResource(R.string.save), onSave, icon = Lucide.Save, variant = ButtonVariant.Text)
    }
}
/** Per-model "supports images" switch: Auto (name heuristic) / On / Off. */
@Composable
internal fun VisionEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    val V = com.ctodrs.saqrcode.core.agent.Vision
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        LabeledIcon(Lucide.Image, stringResource(R.string.vision_title))
        Text(stringResource(R.string.vision_desc, com.ctodrs.saqrcode.features.chat.presentation.ltr(ui.activeModel)), style = Saqr.type.caption, color = c.text3)
        val modes = listOf(V.AUTO, V.ON, V.OFF)
        val guess = stringResource(if (V.heuristic(ui.activeModel)) R.string.vision_yes else R.string.vision_no)
        Segmented(listOf(stringResource(R.string.vision_auto, guess), stringResource(R.string.vision_on), stringResource(R.string.vision_off)),
            modes.indexOf(ui.visionMode).coerceAtLeast(0), { ui.onVisionMode(modes[it]) })
    }
}

// ------------------------------------------------------------------ v0.12 Theme Studio
