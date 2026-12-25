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
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.unit.IntOffset
import com.studynookbible.core.designsystem.Motion
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.style.TextAlign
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
            if (currentTab != null && !wide) AppBottomBar(tabs, currentTab, openTab)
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
            // Between tabs the screens fade through each other; a screen opened on top slides in, and slides back on
            // the way out, following the finger during a back swipe.
            val isTab: (NavDestination) -> Boolean = { featureTab(it) != null || it.route == "home" || it.route == "profile" }
            fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSwitch() = isTab(initialState.destination) && isTab(targetState.destination)
            NavHost(
                navController = nav,
                startDestination = "home",
                modifier = Modifier.weight(1f),
                enterTransition = {
                    if (tabSwitch()) fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = .96f, animationSpec = tween(280, delayMillis = 60))
                    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, Motion.spring<IntOffset>(), initialOffset = { it / 4 }) + fadeIn(tween(200))
                },
                exitTransition = {
                    if (tabSwitch()) fadeOut(tween(90))
                    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, Motion.spring<IntOffset>(), targetOffset = { it / 8 }) + fadeOut(tween(200), targetAlpha = .4f)
                },
                popEnterTransition = {
                    if (tabSwitch()) fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = .96f, animationSpec = tween(280, delayMillis = 60))
                    else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, Motion.spring<IntOffset>(), initialOffset = { it / 8 }) + fadeIn(tween(200), initialAlpha = .4f)
                },
                popExitTransition = {
                    if (tabSwitch()) fadeOut(tween(90))
                    else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, Motion.spring<IntOffset>(), targetOffset = { it / 4 }) + fadeOut(tween(200))
                },
            ) {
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
    val hour=java.time.LocalTime.now().hour
    val greeting=when{firstVisit->R.string.home_welcome_new;hour<12->R.string.home_morning;hour<17->R.string.home_afternoon;else->R.string.home_evening}
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth(),contentPadding=PaddingValues(start=18.dp,end=18.dp,top=20.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        // The date with search and settings on top, the greeting large below it, and the reading language under that.
        item {
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d",LocalConfiguration.current.locales[0])).uppercase(),Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium,letterSpacing=1.sp)
                    HeaderButton(AppIcon.Search,stringResource(R.string.home_search),onSearch)
                    HeaderButton(AppIcon.Settings,stringResource(R.string.settings),onSettings)
                }
                Text(stringResource(greeting),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                LanguageChip(languageModes,s.mode,vm::setMode)
            }
        }
        // Today: where reading left off and the plan's reading, the two things the app is opened for.
        item {
            Card(onClick=onReader,shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary),elevation=CardDefaults.cardElevation(defaultElevation=4.dp)) {
                Column(Modifier.fillMaxWidth().cardPattern(CardPattern.BottomWaves,MaterialTheme.colorScheme.onPrimary.copy(alpha=.4f),animate=true).padding(horizontal=18.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Icon(AppIcon.MenuBook,null,modifier=Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(if(firstVisit)R.string.home_start else R.string.home_continue),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.8f))
                            Text("${currentBook?.englishName?:"John"} ${s.position?.chapter?:1}:${s.position?.verse?:1}",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(currentBookName!=null&&currentBookName!=currentBook?.englishName)Text(currentBookName,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.75f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        Surface(onClick=onReader,color=MaterialTheme.colorScheme.onPrimary,contentColor=MaterialTheme.colorScheme.primary,shape=RoundedCornerShape(50)) { Text(stringResource(R.string.home_open_bible),Modifier.padding(horizontal=18.dp,vertical=9.dp),style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold) }
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.18f))
                    planCard()
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
        item {
            Card(onClick=onDaily,shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
                Column(Modifier.fillMaxWidth().cardPattern(CardPattern.Waves).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.home_today).uppercase(),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,letterSpacing=1.sp,color=MaterialTheme.colorScheme.primary)
                    Text(dailyText.ifBlank{"இன்றைய வேத வசனம் ஏற்றப்படுகிறது…"},color=MaterialTheme.colorScheme.onSurface,fontSize=16.sp,lineHeight=24.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                    Text("${phaseState.daily?.let{"${it.bookId} ${it.chapter}:${it.verse}"}?:stringResource(R.string.home_offline)}  ·  $dailyLanguage",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                HomeActionTile(stringResource(R.string.home_go),"book",onContents,Modifier.weight(1f))
                HomeActionTile(stringResource(R.string.home_ask),"ask",onAsk,Modifier.weight(1f))
                HomeActionTile(stringResource(R.string.home_library),"saved",onLibrary,Modifier.weight(1f))
            }
        }
    }
}

/**
 * The tabs in a floating rounded bar. The open tab widens into a pill with its name;
 * the others show only their icon, named for screen readers.
 */
@Composable
private fun AppBottomBar(tabs:List<Pair<AppTab,AppIcon>>,current:AppTab,onOpen:(AppTab)->Unit) {
    val haptics=LocalHapticFeedback.current
    Surface(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start=16.dp,end=16.dp,bottom=10.dp),
        shape=RoundedCornerShape(30.dp),
        color=MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation=8.dp,
        tonalElevation=2.dp,
    ) {
        Row(Modifier.padding(horizontal=8.dp,vertical=8.dp).selectableGroup(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            tabs.forEach{(tab,icon)->
                val selected=tab==current
                val label=stringResource(tab.label)
                val container by animateColorAsState(if(selected)MaterialTheme.colorScheme.primary else Color.Transparent,Motion.spring(),label="tab")
                val content by animateColorAsState(if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,Motion.spring(),label="tabContent")
                // The icon gives a small bounce each time its tab is chosen.
                val bounce=remember{Animatable(1f)}
                LaunchedEffect(selected){ if(selected){ bounce.snapTo(.8f); bounce.animateTo(1f,spring(dampingRatio=.4f,stiffness=Spring.StiffnessMedium)) } }
                Row(
                    Modifier.height(48.dp).clip(RoundedCornerShape(50)).background(container)
                        .selectable(selected=selected,role=Role.Tab,onClick={ if(!selected)haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onOpen(tab) })
                        .semantics{contentDescription=label}
                        .animateContentSize(Motion.spring())
                        .padding(horizontal=if(selected)16.dp else 13.dp),
                    verticalAlignment=Alignment.CenterVertically,
                ) {
                    Icon(icon,null,tint=content,modifier=Modifier.size(22.dp).graphicsLayer{scaleX=bounce.value;scaleY=bounce.value})
                    AnimatedVisibility(selected,enter=fadeIn(tween(160,delayMillis=80))+expandHorizontally(Motion.spring()),exit=fadeOut(tween(80))+shrinkHorizontally(Motion.spring())) {
                        Text(label,Modifier.padding(start=8.dp),color=content,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold,maxLines=1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(icon:AppIcon,label:String,onClick:()->Unit) {
    Surface(onClick=onClick,shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),modifier=Modifier.size(44.dp)) {
        Box(contentAlignment=Alignment.Center) { Icon(icon,label,tint=MaterialTheme.colorScheme.onSurface,modifier=Modifier.size(22.dp)) }
    }
}

/** The reading language as a small chip; a tap lists the three to switch between. */
@Composable
private fun LanguageChip(modes:List<Pair<ReadingMode,String>>,current:ReadingMode,onSelect:(ReadingMode)->Unit) {
    var open by remember{mutableStateOf(false)}
    Box {
        Surface(onClick={open=true},shape=RoundedCornerShape(50),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.padding(start=12.dp,end=8.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(modes.firstOrNull{it.first==current}?.second?:"English",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
                Text("▾",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded=open,onDismissRequest={open=false}) {
            modes.forEach{(mode,label)->
                DropdownMenuItem(text={Text(label,fontWeight=if(mode==current)FontWeight.SemiBold else FontWeight.Normal)},onClick={onSelect(mode);open=false})
            }
        }
    }
}

@Composable
private fun HomeActionTile(title:String,glyph:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Card(onClick=onClick,modifier=modifier.fillMaxHeight(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=1.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical=14.dp,horizontal=8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            HomeActionGlyph(glyph,Modifier.size(38.dp))
            Text(title,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface,textAlign=TextAlign.Center,maxLines=2)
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
