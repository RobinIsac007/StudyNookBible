package com.studynookbible.feature

import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DailyVerseScreen(onOpenReader:(String,Int,Int)->Unit, vm:PhaseViewModel= hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d=s.daily
    val context=LocalContext.current
    Column(Modifier.fillMaxSize().readableWidth().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.daily_title),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold)
        Text(stringResource(R.string.daily_line),color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(d!=null) {
            Card { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(d.theme.uppercase(),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                Text(s.dailyTextTamil.ifBlank { stringResource(R.string.daily_no_tamil) },style=MaterialTheme.typography.titleLarge)
                Text("தமிழ் · Tamil Old Version (BSI 1957)",style=MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                Text(s.dailyTextMalayalam.ifBlank { "മലയാളം passage unavailable in this edition." },style=MaterialTheme.typography.bodyLarge)
                Text("മലയാളം · Sathyavedapusthakam 1910",style=MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                Text(s.dailyTextEnglish.ifBlank { stringResource(R.string.daily_no_english) },style=MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.edition_web_english),style=MaterialTheme.typography.labelSmall)
                val ref="${d.bookId} ${d.chapter}:${d.verse}"
                Text(ref,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={onOpenReader(d.bookId,d.chapter,d.verse)}){Text(stringResource(R.string.daily_read))}
                    OutlinedButton(onClick={vm.bookmarkDaily(d)}){Text(stringResource(R.string.daily_save))}
                }
                OutlinedButton(onClick={
                    val message=listOf(s.dailyTextTamil,"— $ref · Tamil O.V. (BSI 1957)",s.dailyTextMalayalam,"— $ref · Sathyavedapusthakam 1910",s.dailyTextEnglish,"— $ref · WEB").joinToString("\n")
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message),context.getString(R.string.daily_share_title)))
                }){Text(stringResource(R.string.share))}
            } }
        } else CircularProgressIndicator()
    }
}
