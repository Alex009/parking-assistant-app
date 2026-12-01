package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

@Composable fun CityJourneyMap(district: CityDistrict, copy: Copy, p: LearningProgress, open: (Lesson, Boolean) -> Unit,
    modifier: Modifier = Modifier) {
    val scores=remember(p.best,district.chapter) { (0 until 10).map { p.best["route1-${district.chapter*10+it}"] ?: 0 } }
    val current=district.chapter==p.chapter
    val target=if(current) p.nextRoute%10+1f else 11f
    val last=campaignIndex(p.lastLesson.orEmpty())
    val starting=if(current && last==p.nextRoute-1 && last/10==district.chapter) target-1 else if(current && p.nextRoute%10==0) 0f else target
    var arrived by remember(district.chapter,p.nextRoute) { mutableStateOf(false) }
    LaunchedEffect(district.chapter,p.nextRoute,p.celebratedChapter) { if(!current || p.celebratedChapter>=p.chapter) arrived=true }
    val position = animateFloatAsState(if(arrived) target else starting, tween(1300,easing=FastOutSlowInEasing), label="city-car")
    // Cache the complete map while scrolling, including the rounded stop controls
    // and gradient. The car can still invalidate drawing without recomposition.
    BoxWithConstraints(modifier.fillMaxWidth().cachedDrawingLayer()
        .clip(RoundedCornerShape(24.dp)).background(Color(0xFFE6E3CE))) {
        val stopSize=cityStopSize(copy)
        val half=stopSize.value/2
        val factor=maxWidth.value/CITY_WIDTH
        val worldHeight=maxWidth*(CITY_HEIGHT/CITY_WIDTH)
        CityScenery(district,Modifier.fillMaxWidth().height(worldHeight),scores,carProgress={ if(current) position.value else null })
        district.stops.forEach { stop ->
            val stars=scores[stop.slot]; val next=current && stop.slot==p.nextRoute%10
            val levelIndex=district.chapter*10+stop.slot
            val title=remember(levelIndex,copy.language) { campaignLessonTitle(levelIndex,copy) }
            val description=copy.t(T.stop_of_3_stars, stop.slot+1, title, stars)
            Column(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x=(stop.parking.x*factor-half).dp,y=(stop.parking.y*factor-half).dp)
                .size(stopSize).clip(CircleShape).background(if(stars>0) Mint else if(next) Ink else Color(0xFFFFFCF3))
                .border(if(next) 3.dp else 1.dp,if(next) Gold else Color.White.copy(alpha=.8f),CircleShape)
                .clickable(role=Role.Button) { open(campaignLesson(levelIndex),district.chapter==0) }
                .semantics(mergeDescendants=true) { contentDescription=description },
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                Text(if(stars>0) "✓" else copy.n(stop.slot+1), color=if(stars>0||next) Color.White else Ink,
                    fontSize=if(stars>0) 21.sp else 17.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold)
                if(stars>0) Text("★".repeat(stars),fontSize=9.sp,lineHeight=10.sp,color=Gold)
                else if(next) Text(copy.t(T.go),Modifier.fillMaxWidth(),fontSize=7.sp,lineHeight=11.sp,color=Gold,fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent,Paper,Paper)))
            .padding(top=45.dp,bottom=14.dp,start=14.dp,end=14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            if(current) Text(copy.t(T.complete_all_10_stops_to_open_the_next_district),
                color=Muted,fontSize=11.sp,lineHeight=16.sp)

        }
    }
}

@Composable internal fun cityStopSize(copy: Copy): Dp {
    val density = LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val number = measurer.measure(copy.n(10), MaterialTheme.typography.body1.copy(
        fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold))
    val caption = measurer.measure(copy.t(T.go), MaterialTheme.typography.body1.copy(
        fontSize = 7.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold))
    return maxOf((56f+16f*(density.fontScale-1f).coerceIn(0f,1f)).dp,
        with(density) { (number.size.height + caption.size.height).toDp() } + 4.dp)
}

@Composable fun CityAtlas(copy:Copy,p:LearningProgress,close:()->Unit,select:(Int)->Unit) {
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding(),color=Paper) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(start=20.dp,top=10.dp,end=8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(copy.t(T.your_city),fontSize=26.sp,fontWeight=FontWeight.Bold)
                    }
                    IconButton(onClick=close) { Icon(Icons.Default.Close,copy.t(T.close_city)) }
                }
                LazyVerticalGrid(columns=GridCells.Adaptive(145.dp),modifier=Modifier.weight(1f).testTag("city-atlas"),contentPadding=PaddingValues(16.dp),
                    horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    items((0..p.chapter).reversed().toList(),key={it}) { chapter ->
                        val district=remember(chapter) { generateCityDistrict(chapter) }
                        val complete=chapter<p.chapter
                        Column(Modifier.clip(SmallRounded).background(Color.White).clickable(role=Role.Button) { select(chapter) }
                            .semantics(mergeDescendants=true) { contentDescription="${campaignTitle(chapter,copy)}. ${district.theme.title(copy)}" }) {
                            Box(Modifier.fillMaxWidth().height(176.dp).clip(SmallRounded)) {
                                CityScenery(district,Modifier.fillMaxWidth().height(176.dp))
                                Text(if(complete) "✓  10 / 10" else copy.t(T.you_are_here),color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Bold,
                                    modifier=Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Ink).padding(7.dp))
                            }
                            Column(Modifier.padding(10.dp)) {
                                Text(campaignTitle(chapter,copy),color=Mint,fontSize=10.sp,fontWeight=FontWeight.Bold)
                                Text(district.theme.title(copy),fontWeight=FontWeight.Bold,fontSize=13.sp,lineHeight=18.sp)
                                Text(if(complete) "${copy.n((0 until 10).sumOf { p.best["route1-${chapter*10+it}"]?:0 })} ★" else copy.t(T.continue_route),color=Muted,fontSize=10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
