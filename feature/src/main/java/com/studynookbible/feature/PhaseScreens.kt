package com.studynookbible.feature

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.domain.*
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

@Composable
fun PlansScreen(
    books:List<Book>,
    onOpenReader:(String,Int,Int)->Unit,
    onPlanDetails:(String)->Unit,
    vm:PhaseViewModel=hiltViewModel()
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyVerticalGrid(
        columns=GridCells.Fixed(2),
        modifier=Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
        contentPadding=PaddingValues(start=18.dp,end=18.dp,top=14.dp,bottom=24.dp),
        horizontalArrangement=Arrangement.spacedBy(12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)
    ) {
        item(span={GridItemSpan(maxLineSpan)}) {
            Column(Modifier.padding(bottom=4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text("Reading plans",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                Text("Build a steady rhythm through Scripture.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(span={GridItemSpan(maxLineSpan)}) {
            Row(Modifier.fillMaxWidth().padding(top=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text("YOUR PLANS",style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                Text("${s.plans.size} active",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if(s.plans.isEmpty()) {
            item(span={GridItemSpan(maxLineSpan)}) {
                PlanEmptyCard(title="Your reading journey starts here",body="Choose a plan below to set a pace and follow your progress.")
            }
        } else gridItems(s.plans,key={it.id}) { plan ->
            PlanOverviewCard(
                title=plan.title,
                subtitle=if(plan.paused) "Paused" else "In progress",
                progress=planProgress(plan),
                completed=plan.completedPassageRefs().intersect(plan.allPassageRefs()).size,
                total=plan.allPassageRefs().size,
                detail="${plan.sessions.size} days · started ${plan.startDate}",
                onClick={onPlanDetails(plan.id)}
            )
        }
        item(span={GridItemSpan(maxLineSpan)}) {
            Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text("EXPLORE PLANS",style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                Text("${s.templates.size} plans",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        gridItems(s.templates,key={it.id}) { template ->
            PlanOverviewCard(
                title=template.title,
                subtitle="${template.durationDays} days",
                progress=null,
                completed=null,
                total=template.sessions.size,
                detail=template.coverage,
                onClick={onPlanDetails(template.id)}
            )
        }
        if(s.templates.isEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
            Box(Modifier.fillMaxWidth().padding(28.dp),contentAlignment=Alignment.Center){CircularProgressIndicator()}
        }
    }
}

@Composable
private fun PlanOverviewCard(
    title:String,subtitle:String,progress:Float?,completed:Int?,total:Int,detail:String,onClick:()->Unit
) {
    Card(
        onClick=onClick,
        modifier=Modifier.fillMaxWidth().heightIn(min=224.dp),
        shape=RoundedCornerShape(26.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),
        elevation=CardDefaults.cardElevation(defaultElevation=3.dp,pressedElevation=1.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=CircleShape,modifier=Modifier.size(38.dp)) {
                    Box(contentAlignment=Alignment.Center){Text("✦",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onPrimaryContainer)}
                }
                if(progress!=null) PlanProgressIcon(progress,size=46.dp)
                else Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(50)) {
                    Text(subtitle,Modifier.padding(horizontal=10.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface,maxLines=2,minLines=2)
            if(progress!=null) {
                Text(subtitle,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(progress={progress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(5.dp),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.surfaceVariant)
                Text("${completed?:0} / $total chapters",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("${total} sessions",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,minLines=2)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically) {
                Text("View plan  →",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PlanEmptyCard(title:String,body:String) {
    Card(shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
            Text(body,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailsScreen(
    planId:String,
    books:List<Book>,
    onBack:()->Unit,
    onOpenReader:(String,Int,Int)->Unit,
    onPlanStarted:(String)->Unit,
    vm:PhaseViewModel=hiltViewModel()
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val activePlan=s.plans.firstOrNull{it.id==planId}
    val template=s.templates.firstOrNull{it.id==planId}
    val planTemplate=template ?: activePlan?.let { p -> PlanTemplate(p.templateId,p.title,"Your active reading plan",p.sessions.size,"Personal plan",p.sessions) }
    var expandedDay by remember(planId){mutableIntStateOf(-1)}
    var filter by remember(planId){mutableStateOf("All")}
    var menuExpanded by remember{mutableStateOf(false)}
    var showReset by remember{mutableStateOf(false)}
    val doneRefs=activePlan?.completedPassageRefs()?.intersect(activePlan.allPassageRefs()).orEmpty()
    val allRefs=planTemplate?.sessions?.flatMap{it.split('|').filter(String::isNotBlank)}.orEmpty().toSet()
    val progress=if(allRefs.isEmpty()) 0f else doneRefs.size.toFloat()/allRefs.size
    val nextDay=activePlan?.sessions?.indices?.firstOrNull{it !in activePlan.completed}
    val dayNumber=activePlan?.let{p -> runCatching{java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(p.startDate),LocalDate.now()).toInt()+1}.getOrDefault(1).coerceIn(1,p.sessions.size.coerceAtLeast(1))} ?: 1
    val isLoading=planTemplate==null

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().padding(start=8.dp,end=12.dp,top=6.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,contentDescription="Back",tint=MaterialTheme.colorScheme.onSurface)}
            Column(Modifier.weight(1f)) {
                Text(if(activePlan==null) "Plan preview" else "Plan details",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                Text(activePlan?.let{if(it.paused) "Paused plan" else "Your reading journey"} ?: "Explore the schedule",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if(activePlan!=null) Box {
                IconButton(onClick={menuExpanded=true}){Icon(Icons.Default.MoreVert,contentDescription="Plan options",tint=MaterialTheme.colorScheme.onSurface)}
                DropdownMenu(expanded=menuExpanded,onDismissRequest={menuExpanded=false}) {
                    DropdownMenuItem(text={Text(if(activePlan.paused) "Resume plan" else "Pause plan")},onClick={menuExpanded=false;vm.pausePlan(activePlan)})
                    DropdownMenuItem(text={Text("Shift schedule by one day")},onClick={menuExpanded=false;vm.catchUp(activePlan)})
                    DropdownMenuItem(text={Text("Reset progress")},onClick={menuExpanded=false;showReset=true})
                }
            }
        }

        if(isLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(start=18.dp,end=18.dp,top=4.dp,bottom=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                item {
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Card(shape=RoundedCornerShape(30.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondary),elevation=CardDefaults.cardElevation(defaultElevation=4.dp)) {
                            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.Top) {
                                    Column(Modifier.weight(1f).padding(end=8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                        Text(activePlan?.let{"YOUR JOURNEY"} ?: "PLAN OVERVIEW",style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                                        Text(planTemplate!!.title,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSecondary)
                                        Text("${planTemplate.durationDays} days · ${planTemplate.coverage}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSecondary.copy(alpha=.78f))
                                    }
                                    if(activePlan!=null) PlanProgressIcon(progress,size=62.dp,light=true)
                                    else Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=CircleShape,modifier=Modifier.size(58.dp)) { Box(contentAlignment=Alignment.Center){Text("${planTemplate.sessions.size}",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer)} }
                                }
                                if(activePlan!=null) {
                                    LinearProgressIndicator(progress={progress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(7.dp),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.onSecondary.copy(alpha=.18f))
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                        Text("${doneRefs.size} of ${allRefs.size} chapters",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSecondary)
                                        Text("${(progress*100).toInt()}% complete",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSecondary)
                                    }
                                } else Text(planTemplate.description,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSecondary.copy(alpha=.86f))
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    PlanMetricPill(if(activePlan!=null) "DAY $dayNumber" else "${planTemplate.sessions.size} SESSIONS",light=true)
                                    PlanMetricPill(if(activePlan!=null) "${doneRefs.size} CHAPTERS" else planTemplate.coverage.uppercase(),light=true)
                                }
                            }
                        }
                        if(activePlan!=null && nextDay!=null) {
                            val nextRefs=activePlan.sessions[nextDay].split('|').filter(String::isNotBlank)
                            Card(shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=3.dp)) {
                                Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                        Text("UP NEXT",style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                                        PlanStatusTag("Day ${nextDay+1} · ${if(activePlan.paused) "Paused" else "In progress"}")
                                    }
                                    Text(nextRefs.joinToString("  ·  "){passageLabel(it,books)},style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                                    Text("Open the next chapter and continue where you left off.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top=2.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                Text("Reading schedule",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                                Text("Open a day to see its chapters.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${planTemplate!!.sessions.size} days",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("All","In progress","Completed").forEach { option ->
                                FilterChip(selected=filter==option,onClick={filter=option},label={Text(option)},shape=RoundedCornerShape(50))
                            }
                        }
                    }
                }
                val sessionIndices=planTemplate!!.sessions.indices.filter { index ->
                    val refs=planTemplate.sessions[index].split('|').filter(String::isNotBlank)
                    val count=refs.count{it in doneRefs}
                    val status=when{refs.isNotEmpty()&&count==refs.size->"Completed";count>0->"In progress";else->"Not completed"}
                    when(filter){"Completed"->status=="Completed";"In progress"->status=="In progress";else->true}
                }
                items(sessionIndices,key={"$planId-session-$it"}) { index ->
                    val refs=planTemplate.sessions[index].split('|').filter(String::isNotBlank)
                    val doneCount=refs.count{it in doneRefs}
                    val sessionStatus=when{refs.isNotEmpty()&&doneCount==refs.size->"Completed";doneCount>0->"In progress";else->"Not completed"}
                    val isExpanded=expandedDay==index
                    Card(shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth().clickable{expandedDay=if(isExpanded)-1 else index},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Surface(color=if(sessionStatus=="Completed") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(15.dp),modifier=Modifier.size(46.dp)) {
                                    Box(contentAlignment=Alignment.Center){Text("${index+1}",style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)}
                                }
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                    Text("Day ${index+1}",style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                                    Text(refs.take(2).joinToString(" · "){passageLabel(it,books)}+if(refs.size>2) " +${refs.size-2} more" else "",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                                }
                                Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                    PlanStatusTag(sessionStatus)
                                    Text("$doneCount/${refs.size} read",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if(isExpanded) "⌃" else "⌄",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if(isExpanded) {
                                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                                refs.forEach { ref ->
                                    val isDone=ref in doneRefs
                                    Card(onClick={val parts=ref.split(':');if(parts.size>=2)onOpenReader(parts[0],parts[1].toIntOrNull()?:1,1)},shape=RoundedCornerShape(17.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                            Surface(color=if(isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,shape=CircleShape,modifier=Modifier.size(28.dp)) { Box(contentAlignment=Alignment.Center){Text(if(isDone) "✓" else "→",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=if(isDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)} }
                                            Column(Modifier.weight(1f)) {
                                                Text(passageLabel(ref,books),style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurface)
                                                val book=books.firstOrNull{it.id==ref.substringBefore(':')}
                                                book?.let{Text(it.tamilName,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                                            }
                                            Text(if(isDone) "Completed" else "Read",style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.SemiBold,color=if(isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if(activePlan!=null && doneCount<refs.size) {
                                    OutlinedButton(onClick={vm.completeSession(activePlan,index)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)) { Text("Mark day complete") }
                                }
                            }
                        }
                    }
                }
                if(sessionIndices.isEmpty()) item { PlanEmptyCard(title="No days in this filter",body="Choose another status to see more of this plan.") }
            }
            Surface(color=MaterialTheme.colorScheme.surface,shadowElevation=6.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        Text(if(activePlan==null) "Ready when you are" else if(nextDay==null) "Journey complete" else "Next: Day ${nextDay+1}",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                        Text(if(activePlan==null) "${planTemplate?.durationDays?:0} days · offline" else "${doneRefs.size} of ${allRefs.size} chapters",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick={
                            if(activePlan==null) template?.let{vm.startPlan(it,onPlanStarted)}
                            else if(activePlan.paused) vm.pausePlan(activePlan)
                            else nextDay?.let{day->activePlan.sessions[day].split('|').firstOrNull{it !in doneRefs}?.let{ref->val parts=ref.split(':');if(parts.size>=2)onOpenReader(parts[0],parts[1].toIntOrNull()?:1,1)}}
                        },
                        enabled=activePlan==null || nextDay!=null,
                        shape=RoundedCornerShape(18.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.secondary,contentColor=MaterialTheme.colorScheme.onSecondary)
                    ) { Text(if(activePlan==null) "Start plan" else if(activePlan.paused) "Resume" else if(nextDay==null) "Completed" else "Continue") }
                }
            }
        }
    }
    if(showReset && activePlan!=null) AlertDialog(
        onDismissRequest={showReset=false},
        title={Text("Reset this plan?")},
        text={Text("This clears completed chapters and restarts the schedule today.")},
        confirmButton={TextButton(onClick={vm.resetPlan(activePlan);showReset=false}){Text("Reset plan")}},
        dismissButton={TextButton(onClick={showReset=false}){Text("Cancel")}}
    )
}

@Composable
private fun PlanMetricPill(text:String,light:Boolean=false) {
    Surface(color=if(light) MaterialTheme.colorScheme.onSecondary.copy(alpha=.12f) else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(50)) {
        Text(text,Modifier.padding(horizontal=10.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Medium,color=if(light) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PlanStatusTag(text:String) {
    val complete=text=="Completed"
    Surface(color=if(complete) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(50)) {
        Text(text,Modifier.padding(horizontal=9.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Medium,color=if(complete) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
    }
}

private fun planProgress(plan:PlanProgress):Float {
    val all=plan.allPassageRefs()
    return if(all.isEmpty()) 0f else plan.completedPassageRefs().intersect(all).size.toFloat()/all.size
}

private fun passageLabel(reference:String,books:List<Book>):String {
    val parts=reference.split(':')
    val title=books.firstOrNull{it.id==parts.firstOrNull()}?.englishName?:parts.firstOrNull().orEmpty()
    return "$title ${parts.getOrNull(1).orEmpty()}".trim()
}

@Composable
fun PlanProgressIcon(progress:Float,size:androidx.compose.ui.unit.Dp=44.dp,light:Boolean=false) {
    val percentage=(progress.coerceIn(0f,1f)*100).toInt()
    val track=if(light) MaterialTheme.colorScheme.onSecondary.copy(alpha=.22f) else MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(size),contentAlignment=Alignment.Center) {
        CircularProgressIndicator(progress={progress.coerceIn(0f,1f)},modifier=Modifier.fillMaxSize(),strokeWidth=3.dp,color=MaterialTheme.colorScheme.primary,trackColor=track)
        Text("$percentage%",style=MaterialTheme.typography.labelSmall,fontSize=if(size<50.dp)9.sp else 11.sp,color=if(light) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun DailyVerseScreen(onOpenReader:(String,Int,Int)->Unit, vm:PhaseViewModel= hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d=s.daily
    val context=LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Daily verse",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold)
        Text("A curated offline selection stays the same for your local date.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(d!=null) {
            Card { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(d.theme.uppercase(),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                Text(s.dailyTextTamil.ifBlank { "Tamil passage unavailable in this edition." },style=MaterialTheme.typography.titleLarge)
                Text("தமிழ் · Tamil Old Version (BSI 1957)",style=MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                Text(s.dailyTextMalayalam.ifBlank { "മലയാളം passage unavailable in this edition." },style=MaterialTheme.typography.bodyLarge)
                Text("മലയാളം · Sathyavedapusthakam 1910",style=MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                Text(s.dailyTextEnglish.ifBlank { "English passage unavailable in this edition." },style=MaterialTheme.typography.bodyLarge)
                Text("English · World English Bible",style=MaterialTheme.typography.labelSmall)
                val ref="${d.bookId} ${d.chapter}:${d.verse}"
                Text(ref,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={onOpenReader(d.bookId,d.chapter,d.verse)}){Text("Read in context")}
                    OutlinedButton(onClick={vm.bookmarkDaily(d)}){Text("Save verse")}
                }
                OutlinedButton(onClick={
                    val message=listOf(s.dailyTextTamil,"— $ref · Tamil O.V. (BSI 1957)",s.dailyTextMalayalam,"— $ref · Sathyavedapusthakam 1910",s.dailyTextEnglish,"— $ref · WEB").joinToString("\n")
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message),"Share daily verse"))
                }){Text("Share")}
            } }
        } else CircularProgressIndicator()
    }
}

@Composable
fun NotesScreen(onOpenReader:(String,Int,Int)->Unit, initialReference:String="JHN 3:16", initialTranslationId:String="tamtcv", onBack:()->Unit = {}, vm:PhaseViewModel=hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
}
