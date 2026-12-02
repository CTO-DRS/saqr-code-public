package com.ctodrs.saqrcode.features.developer.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Brands
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.developer.data.DeveloperShare
import com.ctodrs.saqrcode.features.developer.domain.DeveloperBanners
import com.ctodrs.saqrcode.features.developer.domain.UpdateCheck
import com.ctodrs.saqrcode.features.developer.domain.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Auto-advancing banner carousel above the card. Content comes from `DeveloperBanners` (assets JSON). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DeveloperBannerCarousel(
    banners: List<DeveloperBanners.Banner>, modifier: Modifier = Modifier, autoAdvance: Boolean = true,
    onOpen: (String) -> Unit,
) {
    if (banners.isEmpty()) return
    val ar = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ar"
    val pager = androidx.compose.foundation.pager.rememberPagerState { banners.size }
    if (autoAdvance && banners.size > 1) androidx.compose.runtime.LaunchedEffect(banners) {
        while (true) {
            kotlinx.coroutines.delay(5000)
            pager.animateScrollToPage((pager.currentPage + 1) % banners.size)
        }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 12.dp) { i ->
            val b = banners[i]
            val shape = RoundedCornerShape(20.dp)
            val desc = b.title(ar) + ". " + b.body(ar)
            Column(
                Modifier.fillMaxWidth().height(112.dp).clip(shape)
                    .background(Brush.linearGradient(listOf(Color(b.colorA), Color(b.colorB))))
                    .border(1.dp, Color(0x40FFFFFF), shape)
                    .then(if (b.url != null) Modifier.pressable { onOpen(b.url) } else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = desc; if (b.url != null) role = Role.Button }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(b.title(ar), style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, textDirection = TextDirection.Content), color = Color.White, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Text(b.body(ar), style = TextStyle(fontSize = 13.sp, textDirection = TextDirection.Content), color = Color(0xE6FFFFFF), maxLines = 3)
            }
        }
        if (banners.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(banners.size) { i ->
                    Box(Modifier.size(if (i == pager.currentPage) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == pager.currentPage) Color(0xFFA5B4FC) else Color(0x40FFFFFF)))
                }
            }
        }
    }
}
