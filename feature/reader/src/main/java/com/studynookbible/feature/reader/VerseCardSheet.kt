package com.studynookbible.feature.reader

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import com.studynookbible.core.designsystem.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.studynookbible.core.designsystem.AppIcon
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Background and ink of a shareable verse card. */
private enum class CardStyle(val top: Color, val bottom: Color, val ink: Color) {
    Dawn(Color(0xFFF6D6A8), Color(0xFFE59A7B), Color(0xFF3B2418)),
    Meadow(Color(0xFF2F5D50), Color(0xFF173A33), Color(0xFFF3EEDB)),
    Night(Color(0xFF26304F), Color(0xFF0E1224), Color(0xFFE9E4D4)),
    Paper(Color(0xFFFBF6EA), Color(0xFFEFE6D0), Color(0xFF2B2A26)),
}

/** Shows [card] as an image to share, with a choice of styles, or shares it as text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerseCardSheet(card: VerseCard, onShareText: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var style by rememberSaveable { mutableStateOf(CardStyle.Dawn) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.reader_card_title), style = MaterialTheme.typography.titleLarge)
            CardImage(card, style, layer)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = stringResource(R.string.reader_card_style)
                CardStyle.entries.forEach { option ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(option.top, option.bottom)))
                            .border(if (option == style) 3.dp else 1.dp, MaterialTheme.colorScheme.primary.takeIf { option == style } ?: MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { style = option }
                            .semantics { contentDescription = "$label ${option.name}" },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onShareText, Modifier.weight(1f)) { Text(stringResource(R.string.reader_card_share_text)) }
                Button(
                    onClick = {
                        scope.launch {
                            runCatching { context.shareImage(layer.toImageBitmap().asAndroidBitmap()) }
                                .onSuccess { onDismiss() }
                                .onFailure { Toast.makeText(context, R.string.reader_card_failed, Toast.LENGTH_SHORT).show() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(AppIcon.Image, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.reader_card_share_image))
                }
            }
        }
    }
}

/** The square card; it is drawn into [layer] so the same pixels can be shared. */
@Composable
private fun CardImage(card: VerseCard, style: CardStyle, layer: GraphicsLayer) {
    val size = when {
        card.text.length < 120 -> 22.sp
        card.text.length < 260 -> 18.sp
        card.text.length < 480 -> 15.sp
        else -> 12.sp
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(style.top, style.bottom)))
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                card.text,
                color = style.ink,
                fontSize = size,
                lineHeight = size * 1.45f,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                maxLines = 14,
            )
            Spacer(Modifier.height(18.dp))
            Text(card.reference, color = style.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(card.edition, color = style.ink.copy(alpha = .7f), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        Text(
            "Study Nook Bible",
            Modifier.align(Alignment.BottomCenter),
            color = style.ink.copy(alpha = .55f),
            fontSize = 10.sp,
            letterSpacing = 1.sp,
        )
    }
}

/** Saves [bitmap] in the share folder (one file, replaced each time) and opens the share menu. */
private suspend fun Context.shareImage(bitmap: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        File(cacheDir, "verse-cards").apply { mkdirs() }.resolve("verse.png").also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
