package ru.alex009.apps.parking.assistant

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
    val radius=with(density) { (28f+8f*(fontScale-1f).coerceIn(0f,1f)).dp.toPx() }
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
    Text(copy.t("Route", "Маршрут"),fontSize=27.sp,lineHeight=33.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        MiniScore("${p.xp} XP",copy.t("experience", "опыт"),Modifier.weight(1f),compactNumber(p.xp))
        MiniScore("${p.routeStars} ★",copy.t("stars", "звёзды"),Modifier.weight(1f),compactNumber(p.routeStars))
        MiniScore("${p.routeCompleted}",copy.t("stops passed", "остановок"),Modifier.weight(1f),compactNumber(p.routeCompleted))
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth().onGloballyPositioned { districtTop=it.positionInParent().y },verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Eyebrow(campaignTitle(chapter,copy))
            Text(district.theme.title(copy),fontSize=20.sp,fontWeight=FontWeight.Bold,lineHeight=26.sp)
        }
        Text(if(current) "${p.nextRoute%10} / 10" else "10 / 10",color=Mint,fontWeight=FontWeight.Bold)
    }
    if(current) {
        Spacer(Modifier.height(10.dp))
        Primary(copy.t("Continue the route", "Продолжить маршрут"), compactText=copy.t("Continue", "Продолжить")) { open(campaignLesson(p.nextRoute),p.nextRoute<10) }
        Spacer(Modifier.height(12.dp))
    } else TextButton(onClick={viewChapter(p.chapter)},Modifier.fillMaxWidth()) { Text(copy.t("Back to my car →", "Вернуться к моей машине →")) }
    CityJourneyMap(district,copy,p,open,Modifier.onGloballyPositioned { mapTop=it.positionInParent().y;mapWidth=it.size.width })
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick=showCity,Modifier.fillMaxWidth().heightIn(min=48.dp),shape=SmallRounded) { Text(copy.t("Open my city", "Открыть мой город")) }
    OutlinedButton(onClick=own,Modifier.fillMaxWidth().heightIn(min=52.dp),shape=SmallRounded) { Text(copy.t("Recreate my parking situation", "Разобрать свою парковку"),fontSize=13.sp) }
    Spacer(Modifier.height(20.dp))
    DailyCard(copy,p,today) { open(dailyLesson(today),false) }
    TextButton(onClick={basics=!basics; Analytics.feature("basic_lessons", if(basics) "expand" else "collapse")},Modifier.fillMaxWidth()) { Text(copy.t("Basic lessons", "Базовые уроки")) }
    if(basics) lessons().forEach { LessonRow(it,copy,p.best[it.id]?:0) {open(it,true)};Spacer(Modifier.height(6.dp)) }
}
private fun compactNumber(value:Int):String = when {
    value>=1_000_000 -> "${value/1_000_000}m"
    value>=1_000 -> "${value/1_000}k"
    else -> value.toString()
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
        Text(copy.t("Block complete!", "Квартал пройден!"), fontWeight = FontWeight.Bold, fontSize = 26.sp)
    } }, text = { Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(copy.t("Next: ${chapterName(p.chapter, copy)}. Ten new parking challenges.",
            "Дальше — «${chapterName(p.chapter, copy)}». Ещё десять парковочных задач."), color = Muted, lineHeight = 21.sp)
    } }, confirmButton = { Column(Modifier.fillMaxWidth().padding(12.dp)) { Primary(copy.t("Next district", "Следующий квартал"), compactText=copy.t("Continue", "Дальше"), onClick = accept) } })
}
