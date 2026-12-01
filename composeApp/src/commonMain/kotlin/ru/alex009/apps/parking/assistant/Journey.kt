package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable fun JourneyPage(copy: Copy, p: LearningProgress, today: String, open: (Lesson, Boolean) -> Unit, own: () -> Unit,
    scroll: ScrollState, viewportHeight: Int, viewedChapter: Int?, viewChapter: (Int) -> Unit, showCity: () -> Unit) {
    var basics by remember { mutableStateOf(false) }
    var districtTop by remember { mutableStateOf(0f) }
    val density=LocalDensity.current
    val stopSize=cityStopSize(copy)
    val radius=with(density) { (stopSize/2).toPx() }
    var mapTop by remember { mutableStateOf(0f) }
    var mapWidth by remember { mutableStateOf(0) }
    val chapter=(viewedChapter ?: p.chapter).coerceIn(0,p.chapter)
    val district=remember(chapter) { generateCityDistrict(chapter) }
    val current=chapter==p.chapter
    LaunchedEffect(chapter,p.nextRoute,mapTop,mapWidth,viewportHeight,districtTop,radius) {
        if(mapWidth>0 && viewportHeight>0 && mapTop>0) {
            val y=if(current) district.stops[p.nextRoute%10].road.y else 0f
            val firstStop = !current || p.nextRoute%10==0
            val bottom=mapTop+y*mapWidth/CITY_WIDTH+radius
            val target=when {
                firstStop && bottom<=viewportHeight -> 0
                firstStop && bottom-districtTop<=viewportHeight -> districtTop.roundToInt()
                else -> (mapTop+y*mapWidth/CITY_WIDTH-viewportHeight*.48f).roundToInt()
            }.coerceIn(0,scroll.maxValue)
            scroll.animateScrollTo(target)
        }
    }
    Text(copy.t(T.route),fontSize=27.sp,lineHeight=33.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        MiniScore("${copy.n(p.xp)} XP",copy.t(T.experience),Modifier.weight(1f),compactNumber(p.xp,copy))
        MiniScore("${copy.n(p.routeStars)} ★",copy.q(QuantityKey.stars_label,p.routeStars),Modifier.weight(1f),compactNumber(p.routeStars,copy))
        MiniScore(copy.n(p.routeCompleted),copy.q(QuantityKey.stops_label,p.routeCompleted),Modifier.weight(1f),compactNumber(p.routeCompleted,copy))
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth().onGloballyPositioned { districtTop=it.positionInParent().y },verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Eyebrow(campaignTitle(chapter,copy))
            Text(district.theme.title(copy),fontSize=20.sp,fontWeight=FontWeight.Bold,lineHeight=26.sp)
        }
        Text(if(current) copy.ratio(p.nextRoute%10,10) else copy.ratio(10,10),color=Mint,fontWeight=FontWeight.Bold)
    }
    if(current) {
        Spacer(Modifier.height(10.dp))
        Primary(copy.t(T.continue_the_route), compactText=copy.t(T.continue_2)) { open(campaignLesson(p.nextRoute),p.nextRoute<10) }
        Spacer(Modifier.height(12.dp))
    } else TextButton(onClick={viewChapter(p.chapter)},Modifier.fillMaxWidth()) { Text(copy.t(T.back_to_my_car)) }
    CityJourneyMap(district,copy,p,open,Modifier.onGloballyPositioned { mapTop=it.positionInParent().y;mapWidth=it.size.width })
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick=showCity,Modifier.fillMaxWidth().heightIn(min=48.dp),shape=SmallRounded) { Text(copy.t(T.open_my_city)) }
    OutlinedButton(onClick=own,Modifier.fillMaxWidth().heightIn(min=52.dp),shape=SmallRounded) { Text(copy.t(T.recreate_my_parking_situation),fontSize=13.sp) }
    Spacer(Modifier.height(20.dp))
    DailyCard(copy,p,today) { open(dailyLesson(today),false) }
    TextButton(onClick={basics=!basics; Analytics.feature("basic_lessons", if(basics) "expand" else "collapse")},Modifier.fillMaxWidth()) { Text(copy.t(T.basic_lessons)) }
    if(basics) lessons().forEach { LessonRow(it,copy,p.best[it.id]?:0) {open(it,true)};Spacer(Modifier.height(6.dp)) }
}
private fun compactNumber(value:Int,copy:Copy):String = when {
    value>=1_000_000 -> copy.t(T.short_millions,value/1_000_000)
    value>=1_000 -> copy.t(T.short_thousands,value/1_000)
    else -> copy.n(value)
}
@Composable private fun MiniScore(value:String,label:String,modifier:Modifier,compact:String) {
    Column(modifier.clip(SmallRounded).background(Color.White).padding(10.dp)) {
        ActionLabel(value,compact,fontSize=19.sp)
        Text(label,fontSize=10.sp,lineHeight=14.sp,color=Muted)
    }
}
@Composable fun MilestoneDialog(copy: Copy, p: LearningProgress, accept: () -> Unit) {
    AlertDialog(onDismissRequest = accept, shape = Rounded, title = { Column {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { repeat(3) { Icon(Icons.Default.Star,null,Modifier.size(32.dp),tint=Mint) } }; Spacer(Modifier.height(12.dp))
        Text(copy.t(T.block_complete), fontWeight = FontWeight.Bold, fontSize = 26.sp)
    } }, text = { Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(copy.t(T.next_ten_new_parking_challenges, chapterName(p.chapter, copy)), color = Muted, lineHeight = 21.sp)
    } }, confirmButton = { Column(Modifier.fillMaxWidth().padding(12.dp)) { Primary(copy.t(T.next_district), compactText=copy.t(T.action_continue), onClick = accept) } })
}
