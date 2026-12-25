package com.studynookbible.feature

import com.studynookbible.core.designsystem.readableWidth
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import com.studynookbible.core.designsystem.RailWidth
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.ui.platform.LocalConfiguration
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination
import androidx.navigation.navArgument
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.ReadingMode
import com.studynookbible.core.domain.SavedPassage
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

enum class AppTab(@StringRes val label: Int) { Home(R.string.tab_home), Bible(R.string.tab_bible), Plans(R.string.tab_plans), Library(R.string.tab_library), Me(R.string.tab_me) }

/**
 * [onOpenReader] opens the reader at a passage (book, chapter, verse, edition), or where it was left
 * when the book is null. [featureTab] names the tab of a destination that another module owns.
 */
@Composable
fun BibleAppRoot(
    nav: NavHostController,
    onOpenSettings: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenReader: (bookId: String?, chapter: Int, verse: Int, edition: String?) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenAssistant: () -> Unit,
    featureTab: (NavDestination) -> AppTab?,
    todayPlanCard: @Composable () -> Unit,
    featureDestinations: NavGraphBuilder.() -> Unit,
    vm: BibleViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val navEntry by nav.currentBackStackEntryAsState()
    val openCatholicBible: (CatholicBibleEdition) -> Unit = { edition ->
        if (edition == CatholicBibleEdition.Tamil && state.hasEdition(ReadingMode.Thiruviviliam)) {
            onOpenReader(null, 1, 1, com.studynookbible.core.domain.THIRUVIVILIAM_ID)
        } else {
            nav.navigate(edition.route) { launchSingleTop = true }
        }
    }
    val destination = navEntry?.destination
    val currentTab = when {
        destination == null -> null
        else -> featureTab(destination) ?: mapOf("home" to AppTab.Home, "profile" to AppTab.Me)[destination.route]
    }
    val tabs = listOf(AppTab.Home to AppIcon.Home, AppTab.Bible to AppIcon.MenuBook, AppTab.Plans to AppIcon.DateRange, AppTab.Library to AppIcon.Bookmarks, AppTab.Me to AppIcon.AccountCircle)
    val openTab: (AppTab) -> Unit = { tab ->
        when (tab) {
            AppTab.Plans -> onOpenPlans()
            AppTab.Bible -> onOpenReader(null, 1, 1, null)
            AppTab.Library -> onOpenLibrary()
            AppTab.Home -> nav.navigate("home") { launchSingleTop = true }
            AppTab.Me -> nav.navigate("profile") { launchSingleTop = true }
        }
    }
    // Wide windows keep the tabs in a rail at the side, leaving the height for reading.
    val wide = LocalConfiguration.current.screenWidthDp.dp >= RailWidth
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentTab != null && !wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                tabs.forEach { (tab, icon) ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { openTab(tab) },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label), fontSize = 10.sp) },
                    )
                }
            }
        }
    ) { padding ->
        Row(Modifier.padding(padding)) {
            if (currentTab != null && wide) NavigationRail(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                Spacer(Modifier.weight(1f))
                tabs.forEach { (tab, icon) ->
                    NavigationRailItem(
                        selected = currentTab == tab,
                        onClick = { openTab(tab) },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label), fontSize = 10.sp) },
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            NavHost(navController = nav, startDestination = "home", modifier = Modifier.weight(1f)) {
                composable("home") { HomeScreen(state, vm, onReader = { onOpenReader(null, 1, 1, null) }, onSettings = onOpenSettings, onDaily = { nav.navigate("daily") }, planCard = todayPlanCard, onContents = onOpenPicker, onAsk = onOpenAssistant, onLibrary = onOpenLibrary, onSearch = onOpenSearch) }
                composable("daily") { DailyVerseScreen(onOpenReader = { b, c, v -> onOpenReader(b, c, v, null) }) }
                composable("profile") {
                    ProfileScreen(
                        bibleState = state,
                        bibleVm = vm,
                        onCatholicBible = openCatholicBible,
                        onVerseResearch = { nav.navigate("verseResearch") { launchSingleTop = true } }
                    )
                }
                composable("verseResearch") {
                    VerseResearchScreen(
                        onBack = { nav.popBackStack() },
                        onCatholicBible = openCatholicBible
                    )
                }
                CatholicBibleEdition.entries.forEach { edition ->
                    composable(edition.route) {
                        CatholicBibleScreen(edition, onExit = { nav.popBackStack() })
                    }
                }
                featureDestinations()
            }
        }
    }
}

@Composable
private fun HomeScreen(
    s:BibleUiState,vm:BibleViewModel,onReader:()->Unit,onSettings:()->Unit,
    onDaily:()->Unit,planCard:@Composable ()->Unit,onContents:()->Unit,onAsk:()->Unit,onLibrary:()->Unit,onSearch:()->Unit
) {
    val phaseVm:PhaseViewModel=hiltViewModel()
    val phaseState by phaseVm.state.collectAsStateWithLifecycle()
    val currentBook=s.readerBooks.firstOrNull{it.id==s.position?.bookId}
    // Nothing read yet: greet a newcomer rather than welcoming them back.
    val firstVisit=s.firstVisit
    val currentBookName=when(s.mode){ReadingMode.Malayalam->currentBook?.malayalamName;ReadingMode.English,ReadingMode.DouayRheims->currentBook?.englishName;else->currentBook?.tamilName}
    val languageModes=listOf(ReadingMode.Tamil to "தமிழ்",ReadingMode.Malayalam to "മലയാളം",ReadingMode.English to "English")
    val dailyText=when(s.mode){ReadingMode.Malayalam->phaseState.dailyTextMalayalam;ReadingMode.English,ReadingMode.DouayRheims->phaseState.dailyTextEnglish;else->phaseState.dailyTextTamil}
    val dailyLanguage=when(s.mode){ReadingMode.Malayalam->"Sathyavedapusthakam · 1910";ReadingMode.English,ReadingMode.DouayRheims->"World English Bible";else->stringResource(R.string.edition_tamil_ov)}
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth(),contentPadding=PaddingValues(start=18.dp,end=18.dp,top=16.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d",LocalConfiguration.current.locales[0])).uppercase(),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=10.sp,letterSpacing=1.1.sp)
                    Text(stringResource(if(firstVisit)R.string.home_welcome_new else R.string.home_welcome),color=MaterialTheme.colorScheme.onSurface,fontSize=27.sp,fontWeight=FontWeight.SemiBold)
                    Text(stringResource(R.string.home_welcome_line),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                }
                IconButton(onClick=onSettings,modifier=Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)) { Icon(AppIcon.Settings,stringResource(R.string.settings),tint=MaterialTheme.colorScheme.onSurface) }
            }
        }
        item {
            Surface(onClick=onSearch,shape=RoundedCornerShape(50),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal=16.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Icon(AppIcon.Search,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.home_search),color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                languageModes.forEach{(mode,label)->
                    val selected=s.mode==mode
                    Surface(modifier=Modifier.weight(1f).clickable{vm.setMode(mode)},shape=RoundedCornerShape(15.dp),color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,border=if(selected)null else BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
                        Box(Modifier.padding(vertical=11.dp),contentAlignment=Alignment.Center){Text(label,color=if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,fontSize=12.sp,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal)}
                    }
                }
            }
        }
        item {
            Card(onClick=onReader,shape=RoundedCornerShape(28.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primary),elevation=CardDefaults.cardElevation(defaultElevation=4.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min=190.dp).cardPattern(CardPattern.Waves,MaterialTheme.colorScheme.onPrimary.copy(alpha=.42f),animate=true).padding(19.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        Surface(color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.12f),shape=RoundedCornerShape(50)) { Text(stringResource(if(firstVisit)R.string.home_start_here else R.string.home_pick_up),Modifier.padding(horizontal=10.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimary) }
                        Text(stringResource(if(firstVisit)R.string.home_start else R.string.home_continue),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onPrimary)
                        Text("${currentBook?.englishName?:"John"} ${s.position?.chapter?:1}:${s.position?.verse?:1}",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onPrimary)
                        Text(currentBookName?:stringResource(R.string.home_quiet),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.78f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Surface(color=MaterialTheme.colorScheme.onPrimary,shape=RoundedCornerShape(14.dp)) { Text(stringResource(R.string.home_open_bible),Modifier.padding(horizontal=13.dp,vertical=9.dp),style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary) }
                    }
                    HomeBookIllustration(Modifier.size(width=94.dp,height=116.dp))
                }
            }
        }
        item { planCard() }
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.home_stillness),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.home_today),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.home_open),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.clickable(onClick=onDaily).padding(7.dp))
            }
            Spacer(Modifier.height(9.dp))
            Card(onClick=onDaily,shape=RoundedCornerShape(25.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=3.dp)) {
                Column(Modifier.fillMaxWidth().cardPattern(CardPattern.Waves).padding(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
                    Text(dailyText.ifBlank{"இன்றைய வேத வசனம் ஏற்றப்படுகிறது…"},color=MaterialTheme.colorScheme.onSurface,fontSize=19.sp,lineHeight=28.sp,maxLines=4,overflow=TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("${phaseState.daily?.let{"${it.bookId} ${it.chapter}:${it.verse}"}?:stringResource(R.string.home_offline)}  ·  $dailyLanguage",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=10.sp,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("↗",fontSize=18.sp,color=MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.home_explore),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                HomeActionCard(stringResource(R.string.home_go),stringResource(R.string.home_go_line),"book",onContents,Modifier.weight(1f))
                HomeActionCard(stringResource(R.string.home_ask),stringResource(R.string.home_ask_line),"ask",onAsk,Modifier.weight(1f))
            }
            Spacer(Modifier.height(11.dp))
            HomeActionCard(stringResource(R.string.home_library),stringResource(R.string.home_library_line),"saved",onLibrary,Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun HomeActionCard(title:String,subtitle:String,glyph:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Card(onClick=onClick,modifier=modifier.heightIn(min=140.dp),shape=RoundedCornerShape(23.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
        Column(Modifier.fillMaxWidth().heightIn(min=140.dp).cardPattern(CardPattern.Waves).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            HomeActionGlyph(glyph,Modifier.size(42.dp))
            Text(title,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HomeActionGlyph(kind:String,modifier:Modifier=Modifier) {
    val green=MaterialTheme.colorScheme.primary
    Canvas(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(9.dp)) {
        val sw=(size.minDimension*.075f).coerceAtLeast(1.6f)
        when(kind) {
            "book"->{val p=Path().apply{moveTo(size.width*.08f,size.height*.18f);quadraticTo(size.width*.34f,size.height*.08f,size.width*.5f,size.height*.28f);quadraticTo(size.width*.66f,size.height*.08f,size.width*.92f,size.height*.18f);lineTo(size.width*.92f,size.height*.83f);quadraticTo(size.width*.66f,size.height*.73f,size.width*.5f,size.height*.91f);quadraticTo(size.width*.34f,size.height*.73f,size.width*.08f,size.height*.83f);close()};drawPath(p,green,style=Stroke(sw));drawLine(green,Offset(size.width*.5f,size.height*.28f),Offset(size.width*.5f,size.height*.9f),sw)}
            "ask"->{drawCircle(green,radius=size.minDimension*.34f,center=Offset(size.width*.5f,size.height*.45f),style=Stroke(sw));drawLine(green,Offset(size.width*.5f,size.height*.78f),Offset(size.width*.5f,size.height*.83f),sw);drawCircle(green,radius=sw*.55f,center=Offset(size.width*.5f,size.height*.6f))}
            else->{drawPath(Path().apply{moveTo(size.width*.5f,size.height*.88f);cubicTo(size.width*.38f,size.height*.78f,size.width*.1f,size.height*.56f,size.width*.1f,size.height*.32f);cubicTo(size.width*.1f,size.height*.09f,size.width*.39f,size.height*.08f,size.width*.5f,size.height*.28f);cubicTo(size.width*.61f,size.height*.08f,size.width*.9f,size.height*.09f,size.width*.9f,size.height*.32f);cubicTo(size.width*.9f,size.height*.56f,size.width*.62f,size.height*.78f,size.width*.5f,size.height*.88f);close()},green,style=Stroke(sw))}
        }
    }
}

@Composable
private fun HomeBookIllustration(modifier:Modifier=Modifier) {
    val page = MaterialTheme.colorScheme.onPrimary
    val line = page.copy(alpha = .7f)
    Canvas(modifier.clip(RoundedCornerShape(26.dp)).background(page.copy(alpha=.09f)).padding(12.dp)) {
        val p=Path().apply{moveTo(size.width*.06f,size.height*.18f);cubicTo(size.width*.25f,size.height*.1f,size.width*.41f,size.height*.17f,size.width*.5f,size.height*.3f);cubicTo(size.width*.59f,size.height*.17f,size.width*.75f,size.height*.1f,size.width*.94f,size.height*.18f);lineTo(size.width*.94f,size.height*.78f);cubicTo(size.width*.74f,size.height*.71f,size.width*.6f,size.height*.72f,size.width*.5f,size.height*.86f);cubicTo(size.width*.4f,size.height*.72f,size.width*.26f,size.height*.71f,size.width*.06f,size.height*.78f);close()}
        drawPath(p,page.copy(alpha=.12f));drawPath(p,line,style=Stroke(width=size.minDimension*.025f));drawLine(page,Offset(size.width*.5f,size.height*.3f),Offset(size.width*.5f,size.height*.86f),size.minDimension*.025f)
        for(i in 0..2){val y=size.height*(.44f+i*.1f);drawLine(line,Offset(size.width*.14f,y),Offset(size.width*.39f,y),size.minDimension*.018f);drawLine(line,Offset(size.width*.61f,y),Offset(size.width*.86f,y),size.minDimension*.018f)}
    }
}
