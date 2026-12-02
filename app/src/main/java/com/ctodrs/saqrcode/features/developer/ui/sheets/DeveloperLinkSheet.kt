package com.ctodrs.saqrcode.features.developer.ui.sheets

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
import com.ctodrs.saqrcode.features.developer.ui.components.DeveloperLinks
import com.ctodrs.saqrcode.features.developer.ui.components.iconFor
import com.ctodrs.saqrcode.features.developer.ui.components.labelFor
import com.ctodrs.saqrcode.features.developer.ui.components.labelOf
import com.ctodrs.saqrcode.shared.util.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tap on an account: a glass sheet with an on-device QR code, plus Open and Copy link. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DeveloperLinkSheet(link: DeveloperLinks.Link, onDismiss: () -> Unit, onOpen: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xF20B0C24), contentColor = Color.White, scrimColor = Color(0x99000000),
    ) {
        val clip = androidx.compose.ui.platform.LocalClipboardManager.current
        val toastCtx = LocalContext.current
        val copied = stringResource(R.string.dev_qr_copied)
        DeveloperLinkSheetContent(
            link,
            onOpen = { onOpen(); onDismiss() },
            onShareLink = { DeveloperShare.shareLink(toastCtx, link.url) },
            onShareQr = { DeveloperShare.shareQr(toastCtx, link.url, labelOf(link.id, toastCtx)) },
            onCopy = { clip.setText(androidx.compose.ui.text.AnnotatedString(link.url)); android.widget.Toast.makeText(toastCtx, copied, android.widget.Toast.LENGTH_SHORT).show() },
        )
    }
}
@Composable
fun DeveloperLinkSheetContent(link: DeveloperLinks.Link, onOpen: () -> Unit, onCopy: () -> Unit, onShareLink: () -> Unit = {}, onShareQr: () -> Unit = {}) {
    val label = labelFor(link.id)
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color(link.brand)).border(1.dp, Color(0x40FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
                SIcon(iconFor(link.id), size = 20.dp, tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
                Text(stringResource(R.string.dev_qr_scan), style = TextStyle(fontSize = 12.sp), color = Color(0xFFA5B4FC))
            }
        }
        Spacer(Modifier.height(16.dp))
        QrImage(link.url, Modifier.size(208.dp).semantics { contentDescription = "QR: $label" })
        Spacer(Modifier.height(12.dp))
        Text(
            link.url, style = TextStyle(fontSize = 12.sp, textDirection = TextDirection.Ltr, textAlign = TextAlign.Center, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
            color = Color(0xFFCBD5E1),
        )
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetButton(stringResource(R.string.dev_qr_open), Lucide.ExternalLink, true, Modifier.weight(1f), onOpen)
            SheetButton(stringResource(R.string.dev_qr_copy), Lucide.Copy, false, Modifier.weight(1f), onCopy)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetButton(stringResource(R.string.dev_qr_share_link), Lucide.Share2, false, Modifier.weight(1f), onShareLink)
            SheetButton(stringResource(R.string.dev_qr_share_img), Lucide.Image, false, Modifier.weight(1f), onShareQr)
        }
    }
}
@Composable
internal fun SheetButton(text: String, icon: ImageVector, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (primary) Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))) else Brush.linearGradient(listOf(Color(0x1AFFFFFF), Color(0x1AFFFFFF)))
    Row(
        modifier.heightIn(min = 52.dp).clip(shape).background(bg).border(1.dp, Color(0x33FFFFFF), shape).pressable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = text },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 18.dp, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
    }
}
/** White tile with a 2-module quiet zone; the matrix is drawn dark on white so every scanner reads it. */
@Composable
fun QrImage(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) { QrCode.encode(text) }
    androidx.compose.foundation.Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White)) {
        val n = matrix.size + 4
        val cell = size.minDimension / n
        for (y in matrix.indices) for (x in matrix.indices) if (matrix[y][x])
            drawRect(Color(0xFF0B0C24), Offset((x + 2) * cell, (y + 2) * cell), Size(cell + 0.5f, cell + 0.5f))
    }
}
