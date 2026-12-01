package com.ctodrs.saqrcode.features.onboarding.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.ProviderBadge
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.onboarding.ui.components.ArtKeys
import com.ctodrs.saqrcode.features.onboarding.ui.components.ArtPrompts
import com.ctodrs.saqrcode.features.onboarding.ui.components.ArtTerminal
import com.ctodrs.saqrcode.features.onboarding.ui.components.ArtWelcome
import kotlinx.coroutines.launch

private data class Page(val title: Int, val body: Int, val art: @Composable () -> Unit)
/** First-run welcome: four short pages, then straight into the app. */
@Composable
fun OnboardingScreen(onDone: (openSettings: Boolean) -> Unit, initialPage: Int = 0) {
    val c = Saqr.colors
    val pages = listOf(
        Page(R.string.onb1_title, R.string.onb1_body) { ArtWelcome() },
        Page(R.string.onb2_title, R.string.onb2_body) { ArtKeys() },
        Page(R.string.onb3_title, R.string.onb3_body) { ArtTerminal() },
        Page(R.string.onb4_title, R.string.onb4_body) { ArtPrompts() },
    )
    val pager = rememberPagerState(initialPage) { pages.size }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.13f), Color.Transparent), center = Offset(size.width / 2, size.height * 0.3f), radius = size.width),
                radius = size.width, center = Offset(size.width / 2, size.height * 0.3f))
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Sp.sm, vertical = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                SaqrButton(stringResource(R.string.skip), { onDone(false) }, tint = c.text2, variant = ButtonVariant.Text)
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val p = pages[i]
                Column(Modifier.fillMaxSize().padding(horizontal = Sp.xxl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.height(240.dp), contentAlignment = Alignment.Center) { p.art() }
                    Spacer(Modifier.height(Sp.xxl))
                    Text(stringResource(p.title), style = Saqr.type.display.copy(fontSize = Saqr.type.title1.fontSize * 1.15f), color = c.text1, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(Sp.md))
                    Text(stringResource(p.body), style = Saqr.type.body, color = c.text2, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = Sp.lg), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val w by animateDpAsState(if (pager.currentPage == i) 22.dp else 7.dp, tween(220), label = "dot")
                    Box(Modifier.padding(horizontal = 3.dp).height(7.dp).width(w).clip(CircleShape)
                        .background(if (pager.currentPage == i) c.accent else c.borderStrong))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            SaqrButton(
                stringResource(if (last) R.string.onb_start else R.string.next),
                onClick = { if (last) onDone(true) else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Sp.xxl).heightIn(min = 54.dp),
                icon = if (last) Lucide.KeyRound else null,
            )
            Spacer(Modifier.height(Sp.xl))
        }
    }
}
