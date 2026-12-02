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
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Brands
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.developer.data.DeveloperShare
import com.ctodrs.saqrcode.features.developer.domain.DeveloperBanners
import com.ctodrs.saqrcode.features.developer.domain.UpdateCheck
import com.ctodrs.saqrcode.features.developer.ui.sheets.DeveloperLinkSheet
import com.ctodrs.saqrcode.features.developer.domain.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The developer's public links, in display order. Pure data so the list is testable. */
object DeveloperLinks {
    const val NAME = "CTO.DRS"
    const val WEBSITE = "https://cto-drs.com"
    data class Link(val id: String, val url: String, val brand: Long)
    val all = listOf(
        Link("whatsapp", "https://wa.me/message/MVTVWPOPFOVFF1", 0xFF25D366),
        Link("telegram", "https://t.me/CTO_DRS", 0xFF229ED9),
        Link("tiktok", "https://www.tiktok.com/@cto.drs", 0xFF111111),
        Link("instagram", "https://www.instagram.com/cto.drs", 0xFFE1306C),
        Link("x", "https://x.com/cto_drs", 0xFF000000),
        Link("youtube", "https://youtube.com/@cto-drs", 0xFFFF0000),
        Link("github", "https://github.com/CTO-DRS", 0xFF24292F),
        Link("website", WEBSITE, 0xFF4F46E5),
    )
}
internal fun iconFor(id: String): ImageVector = when (id) {
    "website" -> Lucide.Globe
    "github" -> Brands.GitHub
    "x" -> Brands.X
    "instagram" -> Brands.Instagram
    "tiktok" -> Brands.TikTok
    "youtube" -> Brands.YouTube
    "telegram" -> Brands.Telegram
    else -> Brands.WhatsApp
}
@Composable
internal fun labelFor(id: String): String = stringResource(when (id) {
    "website" -> R.string.dev_l_website
    "github" -> R.string.dev_l_github
    "x" -> R.string.dev_l_x
    "instagram" -> R.string.dev_l_instagram
    "tiktok" -> R.string.dev_l_tiktok
    "youtube" -> R.string.dev_l_youtube
    "telegram" -> R.string.dev_l_telegram
    else -> R.string.dev_l_whatsapp
})
internal fun labelOf(id: String, ctx: android.content.Context): String = ctx.getString(when (id) {
    "website" -> R.string.dev_l_website
    "github" -> R.string.dev_l_github
    "x" -> R.string.dev_l_x
    "instagram" -> R.string.dev_l_instagram
    "tiktok" -> R.string.dev_l_tiktok
    "youtube" -> R.string.dev_l_youtube
    "telegram" -> R.string.dev_l_telegram
    else -> R.string.dev_l_whatsapp
})
private val Ring = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF06B6D4), Color(0xFFA855F7)))
private val Rim = Brush.linearGradient(listOf(Color(0x5C8E5BD0), Color(0x5C5558C2), Color(0x5C2FA9C0)))
/** "About the developer": glass panel, ringed photo with verified badge, name, role, brand-coloured link grid, footer. */
@Composable
fun DeveloperCard(
    modifier: Modifier = Modifier, versionName: String = "", onOpen: ((String) -> Unit)? = null,
    initialUpdate: UpdateCheck.State = UpdateCheck.State.Idle,
    fetchReleases: suspend () -> String = { withContext(Dispatchers.IO) { UpdateCheck.fetch() } },
) {
    val ctx = LocalContext.current
    val open = onOpen ?: { url -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; Unit }
    var viewer by remember { mutableStateOf(false) }
    var sheetFor by remember { mutableStateOf<DeveloperLinks.Link?>(null) }
    val shape = RoundedCornerShape(24.dp)
    val photoDesc = stringResource(R.string.dev_photo_desc, DeveloperLinks.NAME)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Color(0xF20B0C24)).background(Color(0x0CFFFFFF))
            .background(Brush.verticalGradient(listOf(Color(0x1CFFFFFF), Color.Transparent), endY = 160f))
            .border(1.dp, Rim, shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(96.dp)) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Ring).padding(3.dp).clip(CircleShape).background(Color(0xFF161437)).padding(3.dp)) {
                Image(
                    painterResource(R.drawable.dev_avatar), contentDescription = photoDesc, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape).clickable(role = Role.Button) { viewer = true },
                )
            }
            Box(
                Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape).background(Color(0xFF1D9BF0)).border(2.dp, Color(0xFF161437), CircleShape),
                contentAlignment = Alignment.Center,
            ) { SIcon(Lucide.Check, size = 14.dp, tint = Color.White) }
        }
        Spacer(Modifier.height(12.dp))
        Text(DeveloperLinks.NAME, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, textDirection = TextDirection.Ltr), color = Color.White)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.dev_role), style = TextStyle(fontSize = 13.sp, textDirection = TextDirection.Content, textAlign = TextAlign.Center), color = Color(0xFFA5B4FC))
        Spacer(Modifier.height(16.dp))
        DeveloperLinks.all.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { link ->
                    val label = labelFor(link.id)
                    Column(
                        Modifier.width(68.dp).minimumInteractiveComponentSize().pressable { sheetFor = link }
                            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(Color(link.brand)).border(1.dp, Color(0x40FFFFFF), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { SIcon(iconFor(link.id), size = 22.dp, tint = Color.White) }
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = TextStyle(fontSize = 11.sp, textAlign = TextAlign.Center, textDirection = TextDirection.Content), color = Color(0xFFCBD5E1), maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val appMsg = stringResource(R.string.dev_share_app_msg, UpdateCheck.RELEASES_PAGE)
        val allHeader = stringResource(R.string.dev_share_all_header)
        val names = DeveloperLinks.all.map { labelFor(it.id) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SaqrButton(stringResource(R.string.dev_share_app), onClick = { DeveloperShare.shareApp(ctx, appMsg) }, modifier = Modifier.weight(1f), icon = Lucide.Share2, variant = ButtonVariant.SheetPrimary)
            SaqrButton(stringResource(R.string.dev_share_all), onClick = {
                DeveloperShare.shareLink(ctx, DeveloperShare.allAccountsText(allHeader, DeveloperLinks.all.mapIndexed { i, l -> names[i] to l.url }))
            }, modifier = Modifier.weight(1f), icon = Lucide.Users, variant = ButtonVariant.Sheet)
        }
        Spacer(Modifier.height(12.dp))
        var update by remember { mutableStateOf(initialUpdate) }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val ver = versionName
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dev_version_line, ver), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Content), color = Color.White)
                val statusText = when (val u = update) {
                    UpdateCheck.State.Idle -> null
                    UpdateCheck.State.Checking -> stringResource(R.string.dev_checking)
                    UpdateCheck.State.UpToDate -> stringResource(R.string.dev_up_to_date)
                    is UpdateCheck.State.Available -> stringResource(R.string.dev_update_available, u.version)
                    UpdateCheck.State.Failed -> stringResource(R.string.dev_update_failed)
                }
                if (statusText != null) Text(statusText, style = TextStyle(fontSize = 12.sp, textDirection = TextDirection.Content), color = if (update is UpdateCheck.State.Available) Color(0xFF86EFAC) else if (update == UpdateCheck.State.Failed) Color(0xFFFCA5A5) else Color(0xFFA5B4FC))
            }
            val avail = update as? UpdateCheck.State.Available
            SaqrButton(if (avail != null) stringResource(R.string.dev_get_update) else stringResource(R.string.dev_check_update), onClick = {
                if (avail != null) open(avail.url)
                else if (update != UpdateCheck.State.Checking) {
                    update = UpdateCheck.State.Checking
                    scope.launch { update = runCatching { UpdateCheck.parse(fetchReleases(), ver) }.getOrDefault(UpdateCheck.State.Failed) }
                }
            }, modifier = Modifier.width(168.dp), icon = if (avail != null) Lucide.CloudDownload else Lucide.RefreshCw, variant = if (avail != null) ButtonVariant.SheetPrimary else ButtonVariant.Sheet)
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.dev_footer, versionName), style = TextStyle(fontSize = 11.sp, textDirection = TextDirection.Content), color = Color(0xFF64748B))
    }
    sheetFor?.let { l -> DeveloperLinkSheet(l, onDismiss = { sheetFor = null }, onOpen = { open(l.url) }) }
    if (viewer) Dialog(onDismissRequest = { viewer = false }) {
        Image(
            painterResource(R.drawable.dev_avatar), contentDescription = photoDesc, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)).clickable { viewer = false },
        )
    }
}
