package com.studynookbible.feature

import android.content.Intent
import android.app.Activity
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
import androidx.compose.ui.platform.LocalView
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
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.ReadingMode
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.designsystem.BibleTheme
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
fun BibleAppRoot(vm: BibleViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val navEntry by nav.currentBackStackEntryAsState()
    val showBottomBar = navEntry?.destination?.route in setOf("home", "reader", "plans", "saved", "profile")
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = android.graphics.Color.rgb(240, 241, 240)
            window.navigationBarColor = android.graphics.Color.rgb(240, 241, 240)
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }
    BibleTheme {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                listOf("Home" to Icons.Default.Home, "Bible" to Icons.Default.MenuBook, "Plans" to Icons.Default.DateRange, "Saved" to Icons.Default.Bookmarks, "Profile" to Icons.Default.AccountCircle).forEach { (name, icon) ->
                    NavigationBarItem(selected = state.activeTab == name, onClick = { vm.setTab(name); nav.navigate(if (name == "Bible") "reader" else name.lowercase()) { launchSingleTop = true } }, icon = { Icon(icon, contentDescription = name) }, label = { Text(name, fontSize = 10.sp) })
                }
            }
        }
    ) { padding ->
        NavHost(navController = nav, startDestination = if ((view.context as? Activity)?.intent?.getBooleanExtra("open_plans",false)==true) "plans" else "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(state, vm, onReader = { vm.openReader(); nav.navigate("reader") }, onSearch = { nav.navigate("search") }, onSettings = { nav.navigate("settings") }, onDaily = { nav.navigate("daily") }, onPlans = { nav.navigate("plans") }, onContents = { nav.navigate("toc") }, onNotes = { nav.navigate("notes") }, onAsk = { nav.navigate("ai") }, onSaved = { nav.navigate("saved") }) }
            composable("reader") { ReaderScreen(state, vm, onSearch = { nav.navigate("search") }, onContents = { nav.navigate("toc") }, onNotes = { nav.navigate("notes") }, onAsk = { nav.navigate("ai") }, onPlans = { nav.navigate("plans") }) }
            composable("toc") { TableOfContentsScreen(state.books, state.bookId, state.chapter, onBack = { nav.popBackStack() }, onSelectChapter = { b, c -> vm.openReader(b, c); nav.popBackStack() }) }
            composable("search") { SearchScreen(state, vm, onOpen = { p -> vm.openSearchResult(p); nav.navigate("reader") }) }
            composable("saved") { SavedScreen(state, vm, onOpen = { p -> vm.openReader(p.bookId, p.chapter, p.verse, p.translationId); nav.navigate("reader") }, onNotes = { nav.navigate("notes") }) }
            composable("settings") { SettingsScreen(state, vm, onCredits = { nav.navigate("credits") }, onPage = { nav.navigate(it) }) }
            composable("plans") { PlansScreen(state.books, onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }, onPlanDetails = { id -> nav.navigate("planDetails/$id") }) }
            composable("planDetails/{planId}") { entry -> PlanDetailsScreen(entry.arguments?.getString("planId").orEmpty(),state.books,onBack={nav.popBackStack()},onOpenReader={b,c,v->vm.openReader(b,c,v);nav.navigate("reader")},onPlanStarted={id->nav.navigate("planDetails/$id"){popUpTo("plans")}}) }
            composable("daily") { DailyVerseScreen(onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }) }
            composable("notes") { NotesScreen(onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }, initialReference = "${state.bookId} ${state.chapter}:${state.position?.verse ?: 1}", onBack = { nav.popBackStack() }) }
            composable("history") { HistoryScreen(onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }) }
            composable("reminders") { ReminderScreen() }
            composable("backup") { BackupScreen() }
            composable("profile") { ProfileScreen(onChallenges = { nav.navigate("challenges") }, onJourneys = { nav.navigate("journeys") }, onHistory = { nav.navigate("history") }) }
            composable("challenges") { ChallengesScreen(onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }) }
            composable("journeys") { JourneysScreen(onOpenReader = { b,c,v -> vm.openReader(b,c,v); nav.navigate("reader") }) }
            composable("ai") { AiStudyScreen(state, onBack = { nav.popBackStack() }) }
            composable("credits") { CreditsScreen() }
        }
    }
    }
}

@Composable
private fun HomeScreen(
    s:BibleUiState,vm:BibleViewModel,onReader:()->Unit,onSearch:()->Unit,onSettings:()->Unit,
    onDaily:()->Unit,onPlans:()->Unit,onContents:()->Unit,onNotes:()->Unit,onAsk:()->Unit,onSaved:()->Unit
) {
    val phaseVm:PhaseViewModel=hiltViewModel()
    val phaseState by phaseVm.state.collectAsStateWithLifecycle()
    val currentPlan=phaseState.plans.firstOrNull{!it.paused}?:phaseState.plans.firstOrNull()
    val currentBook=s.books.firstOrNull{it.id==s.position?.bookId}
    val currentBookName=when(s.mode){ReadingMode.Malayalam->currentBook?.malayalamName;ReadingMode.English->currentBook?.englishName;else->currentBook?.tamilName}
    val languageModes=listOf(ReadingMode.Tamil to "தமிழ்",ReadingMode.Malayalam to "മലയാളം",ReadingMode.English to "English")
    val dailyText=when(s.mode){ReadingMode.Malayalam->phaseState.dailyTextMalayalam;ReadingMode.English->phaseState.dailyTextEnglish;else->phaseState.dailyTextTamil}
    val dailyLanguage=when(s.mode){ReadingMode.Malayalam->"Sathyavedapusthakam · 1910";ReadingMode.English->"World English Bible";else->"Tamil Old Version · BSI 1957"}
    val planProgress=currentPlan?.let{if(it.sessions.isEmpty())0f else it.completed.size.toFloat()/it.sessions.size}?:0f
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),contentPadding=PaddingValues(start=18.dp,end=18.dp,top=16.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d",java.util.Locale.ENGLISH)).uppercase(),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=10.sp,letterSpacing=1.1.sp)
                    Text("Welcome back",color=MaterialTheme.colorScheme.onSurface,fontSize=27.sp,fontWeight=FontWeight.SemiBold)
                    Text("Make a little room for the Word today.",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                }
                IconButton(onClick=onSettings,modifier=Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)) { Icon(Icons.Default.Settings,"Settings",tint=MaterialTheme.colorScheme.onSurface) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f).clip(RoundedCornerShape(19.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick=onSearch).padding(horizontal=14.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Search,"",tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(19.dp))
                    Text("Search a verse or topic",Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
                }
                Surface(onClick=onSearch,shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.secondary,modifier=Modifier.size(52.dp)) { Box(contentAlignment=Alignment.Center){Text("⌕",fontSize=25.sp,color=MaterialTheme.colorScheme.onSecondary)} }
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
                Row(Modifier.fillMaxWidth().heightIn(min=190.dp).padding(19.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        Surface(color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.12f),shape=RoundedCornerShape(50)) { Text("PICK UP WHERE YOU LEFT OFF",Modifier.padding(horizontal=10.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimary) }
                        Text("Continue reading",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onPrimary)
                        Text("${currentBook?.englishName?:"John"} ${s.position?.chapter?:1}:${s.position?.verse?:1}",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onPrimary)
                        Text(currentBookName?:"Your next quiet moment is here.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.78f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Surface(color=MaterialTheme.colorScheme.onPrimary,shape=RoundedCornerShape(14.dp)) { Text("Open Bible  →",Modifier.padding(horizontal=13.dp,vertical=9.dp),style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary) }
                    }
                    HomeBookIllustration(Modifier.size(width=94.dp,height=116.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text("Your reading plan",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                    Text("A steady step, one session at a time.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("SEE ALL  →",color=MaterialTheme.colorScheme.primary,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clickable(onClick=onPlans).padding(7.dp))
            }
            Spacer(Modifier.height(9.dp))
            Card(onClick=onPlans,shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=3.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)) {
                    PlanProgressIcon(planProgress,size=54.dp)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Text(currentPlan?.title?:"Find a plan that fits your pace",style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(currentPlan?.let{"${it.completed.size} of ${it.sessions.size} sessions${if(it.paused)" · paused" else " complete"}"}?:"Choose a reading path to begin",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(progress={planProgress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                    }
                    Text("›",fontSize=28.sp,color=MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text("A moment of stillness",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                    Text("Today’s Scripture",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("OPEN  →",style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.clickable(onClick=onDaily).padding(7.dp))
            }
            Spacer(Modifier.height(9.dp))
            Card(onClick=onDaily,shape=RoundedCornerShape(25.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=3.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
                    Text(dailyText.ifBlank{"இன்றைய வேத வசனம் ஏற்றப்படுகிறது…"},color=MaterialTheme.colorScheme.onSurface,fontSize=19.sp,lineHeight=28.sp,maxLines=4,overflow=TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("${phaseState.daily?.let{"${it.bookId} ${it.chapter}:${it.verse}"}?:"Offline"}  ·  $dailyLanguage",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=10.sp,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("↗",fontSize=18.sp,color=MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            Text("Explore",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                HomeActionCard("Go to passage","Browse books and chapters","book",onContents,Modifier.weight(1f))
                HomeActionCard("My notes","Keep a thought","notes",onNotes,Modifier.weight(1f))
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                HomeActionCard("Ask the Bible","Explore a question","ask",onAsk,Modifier.weight(1f))
                HomeActionCard("Saved verses","Your bookmarks","saved",onSaved,Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeActionCard(title:String,subtitle:String,glyph:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Card(onClick=onClick,modifier=modifier.heightIn(min=140.dp),shape=RoundedCornerShape(23.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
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
            "notes"->{drawRoundRect(green,topLeft=Offset(size.width*.17f,size.height*.08f),size=androidx.compose.ui.geometry.Size(size.width*.66f,size.height*.84f),cornerRadius=androidx.compose.ui.geometry.CornerRadius(sw*2),style=Stroke(sw));for(i in 0..2)drawLine(green,Offset(size.width*.3f,size.height*(.38f+i*.19f)),Offset(size.width*.68f,size.height*(.38f+i*.19f)),sw)}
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

// Dummy composable stubs to preserve internal file navigation references
@Composable private fun SearchScreen(s: BibleUiState, vm: BibleViewModel, onOpen: (Passage) -> Unit) {}
@Composable private fun SettingsScreen(s: BibleUiState, vm: BibleViewModel, onCredits: () -> Unit, onPage: (String) -> Unit) {}
@Composable private fun HistoryScreen(onOpenReader: (String, Int, Int) -> Unit) {}
@Composable private fun ReminderScreen() {}
@Composable private fun BackupScreen() {}
@Composable private fun ChallengesScreen(onOpenReader: (String, Int, Int) -> Unit) {}
@Composable private fun JourneysScreen(onOpenReader: (String, Int, Int) -> Unit) {}
@Composable private fun CreditsScreen() {}
