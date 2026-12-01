package com.ctodrs.saqrcode.designsystem.components.buttons

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.ButtonDimens
import com.ctodrs.saqrcode.designsystem.theme.DarkSaqr
import com.ctodrs.saqrcode.designsystem.theme.LightSaqr
import com.ctodrs.saqrcode.designsystem.theme.SaqrTheme
import com.ctodrs.saqrcode.designsystem.theme.SaqrType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The unified button family: token resolution per variant/size/state, plus TalkBack semantics and RTL order. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
class SaqrButtonTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val type = SaqrType()
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun `labelled variants keep their heights and content colours`() {
        val c = DarkSaqr
        val primary = buttonStyle(ButtonVariant.Primary, ButtonSize.Medium, true, null, c, type)
        assertEquals(ButtonDimens.primaryHeight, primary.minHeight); assertEquals(c.onAccent, primary.content)
        assertEquals(c.text3, buttonStyle(ButtonVariant.Primary, ButtonSize.Medium, false, null, c, type).content)
        val secondary = buttonStyle(ButtonVariant.Secondary, ButtonSize.Medium, true, null, c, type)
        assertEquals(ButtonDimens.secondaryHeight, secondary.minHeight); assertEquals(c.border, secondary.border); assertEquals(c.text1, secondary.content)
        assertEquals(c.danger, buttonStyle(ButtonVariant.Secondary, ButtonSize.Medium, true, c.danger, c, type).content)
        val text = buttonStyle(ButtonVariant.Text, ButtonSize.Medium, true, null, c, type)
        assertEquals(ButtonDimens.textHeight, text.minHeight); assertNull(text.fill); assertEquals(c.accentText, text.content)
        assertEquals(ButtonDimens.sheetHeight, buttonStyle(ButtonVariant.SheetPrimary, ButtonSize.Medium, true, null, c, type).minHeight)
        for (v in ButtonVariant.entries) assertEquals(ButtonDimens.smallHeight, buttonStyle(v, ButtonSize.Small, true, null, c, type).minHeight)
    }

    @Test fun `icon variants keep their sizes and highlighted states in every theme`() {
        for (c in listOf(DarkSaqr, LightSaqr)) {
            assertEquals(ButtonDimens.glass, iconButtonStyle(IconButtonVariant.Glass, ButtonSize.Medium, true, false, null, c).container)
            assertEquals(c.accentSoft, iconButtonStyle(IconButtonVariant.Glass, ButtonSize.Medium, true, true, null, c).fill)
            assertEquals(ButtonDimens.bar, iconButtonStyle(IconButtonVariant.Bar, ButtonSize.Medium, true, false, null, c).container)
            val push = iconButtonStyle(IconButtonVariant.Header, ButtonSize.Medium, true, true, null, c)
            assertEquals(c.accent, push.fill); assertEquals(c.onAccent, push.content)
            assertEquals(c.surface2, iconButtonStyle(IconButtonVariant.Header, ButtonSize.Medium, false, true, null, c).fill)
            assertEquals(c.accentText, iconButtonStyle(IconButtonVariant.Tool, ButtonSize.Medium, false, true, null, c).content)
            val chrome = iconButtonStyle(IconButtonVariant.Ghost, ButtonSize.Small, true, false, c.text2, c)
            assertEquals(ButtonDimens.small, chrome.container); assertTrue(chrome.minTouch); assertEquals(c.text2, chrome.content)
        }
    }

    @Test fun `icon buttons announce as buttons with a label, selected and disabled states`() {
        var taps = 0
        rule.setContent {
            SaqrTheme("dark") {
                Column {
                    SaqrIconButton(Lucide.ThumbsUp, "جيد", { taps++ }, variant = IconButtonVariant.Bar, selected = true)
                    SaqrIconButton(Lucide.ArrowUpFromLine, "دفع", { taps++ }, variant = IconButtonVariant.Header, enabled = false)
                    SaqrIconButton(Lucide.Copy, "نسخ", { taps++ }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
                }
            }
        }
        rule.onNodeWithContentDescription("جيد").assert(isButton).assertIsSelected().performClick()
        rule.onNodeWithContentDescription("دفع").assertIsNotEnabled().performClick()
        rule.onNodeWithContentDescription("نسخ").assert(isButton).performClick()
        assertEquals(2, taps)
    }

    @Test fun `labelled button is a button and its icon leads at the reading start in RTL`() {
        var taps = 0
        rule.setContent { SaqrTheme("dark") { SaqrButton("إضافة", { taps++ }, icon = Lucide.Plus) } }
        val node = rule.onNode(hasText("إضافة") and hasClickAction()).assert(isButton).assertHeightIsAtLeast(48.dp)
        node.performClick()
        assertEquals(1, taps)
        val row = node.fetchSemanticsNode().boundsInRoot
        val label = rule.onNode(hasText("إضافة"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // RTL mirrors the row: icon + gap sit on the right (reading start), so the label is further from the right edge.
        assertTrue((row.right - label.right) > (label.left - row.left))
    }
}
