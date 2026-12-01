package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun LearnPage(copy: Copy, progress: LearningProgress, today: String, open: (Lesson, Boolean) -> Unit) {
    val all = remember { lessons() }; val next = all.firstOrNull { (progress.best[it.id] ?: 0) == 0 } ?: all[1]
    PageTitle(copy.t(T.lessons))
    Column(Modifier.fillMaxWidth().clip(Rounded).background(Ink)) {
        Column(Modifier.padding(20.dp)) {
            Eyebrow(copy.t(T.next_lesson), BrightMint)
            Spacer(Modifier.height(8.dp)); Text(copy.title(next), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp)); Text(copy.detail(next), color = Color(0xFFBCD0DB), fontSize = 13.sp, lineHeight = 19.sp)
        }
        ParkingMap(next, next.initial, 0f, true, miniature = true, modifier = Modifier.fillMaxWidth().height(155.dp))
        Column(Modifier.padding(16.dp)) { Primary(copy.t(T.let_s_park_short_lesson)) { open(next, true) } }
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Color.White).padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Stat(copy.ratio(progress.completed,6), copy.q(QuantityKey.lessons_label, progress.completed))
        Stat(copy.n(progress.practices), copy.q(QuantityKey.parks_label, progress.practices))
    }
    Spacer(Modifier.height(16.dp)); DailyCard(copy, progress, today) { open(dailyLesson(today), false) }
    Spacer(Modifier.height(24.dp)); Eyebrow(copy.t(T.your_parking_toolkit)); Spacer(Modifier.height(10.dp))
    all.forEach { LessonRow(it, copy, progress.best[it.id] ?: 0) { open(it, true) }; Spacer(Modifier.height(8.dp)) }
}
@Composable fun Stat(value: String, label: String) {
    Column { Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold); Text(label, fontSize = 11.sp, color = Muted) }
}
@Composable fun DailyCard(copy: Copy, progress: LearningProgress, today: String, open: () -> Unit) {
    val done = (progress.best["daily-$today"] ?: 0) > 0
    Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Color(0xFFE0F2EB)).clickable(onClick = open).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (done) Icons.Default.Check else Icons.Default.DateRange, null, tint = Mint)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(copy.t(if (done) T.daily_parking_complete else T.daily_parking), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Mint)
    }
}
@Composable fun LessonRow(lesson: Lesson, copy: Copy, stars: Int, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Color.White).clickable(onClick = open).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (stars > 0) Color(0xFFE0F2EB) else Paper), Alignment.Center) {
            if (stars > 0) Icon(Icons.Default.Check, null, tint = Mint) else Text(copy.n(lesson.number), color = Muted, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(copy.title(lesson), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp)); Text(if (stars > 0) "★".repeat(stars) + "☆".repeat(3 - stars) else copy.detail(lesson), fontSize = 11.sp, color = if (stars > 0) Mint else Muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}
@Composable fun PracticePage(copy: Copy, progress: LearningProgress, today: String, open: (Lesson, Boolean) -> Unit) {
    PageTitle(copy.t(T.practice), copy.t(T.repeat_a_maneuver_without_hints_you_can_always_turn))
    DailyCard(copy, progress, today) { open(dailyLesson(today), false) }
    Spacer(Modifier.height(24.dp)); Eyebrow(copy.t(T.choose_your_maneuver)); Spacer(Modifier.height(12.dp))
    lessons().forEach { LessonRow(it, copy, progress.best[it.id] ?: 0) { open(it, false) }; Spacer(Modifier.height(8.dp)) }
}
@Composable fun ProgressPage(copy: Copy, progress: LearningProgress, today: String, open: (Lesson) -> Unit) {
    PageTitle(copy.t(T.progress))
    Column(Modifier.fillMaxWidth().clip(Rounded).background(Ink).padding(22.dp)) {
        Eyebrow(copy.t(T.completed), BrightMint)
        Spacer(Modifier.height(12.dp)); Text(copy.n(progress.routeCompleted), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
        Text(copy.q(QuantityKey.route_label, progress.routeCompleted), color = Color(0xFFBCD0DB))
        Spacer(Modifier.height(16.dp)); LinearProgressIndicator((progress.routeCompleted % 10) / 10f, Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = BrightMint, backgroundColor = Color(0xFF355261))
    }
    Spacer(Modifier.height(20.dp))
    Column(Modifier.fillMaxWidth().clip(Rounded).background(Color.White).padding(20.dp)) {
        Eyebrow(copy.t(T.last_seven_days)); Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (-6..0).forEach { offset -> val day = localDay(offset); val done = day in progress.days
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (done) Mint else Paper), Alignment.Center) {
                        if (done) Icon(Icons.Default.Check, null, Modifier.size(17.dp), tint = Color.White) else Text(copy.n(day.takeLast(2).toInt()), color = Muted, fontSize = 10.sp, lineHeight=12.sp)
                    }
                    if (day == today) Text(copy.t(T.today), fontSize = 9.sp, color = Mint, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp)); Text("${copy.n(progress.xp)} XP · ${copy.n(progress.routeStars)} ★ · ${campaignTitle(progress.chapter, copy)}", fontWeight=FontWeight.Bold, color=Mint)
    Spacer(Modifier.height(20.dp)); Stat(copy.n(progress.practices), copy.q(QuantityKey.attempts_label, progress.practices))
    Spacer(Modifier.height(24.dp)); Eyebrow(copy.t(T.revisit_a_skill)); Spacer(Modifier.height(10.dp))
    lessons().forEach { LessonRow(it, copy, progress.best[it.id] ?: 0) { open(it) }; Spacer(Modifier.height(8.dp)) }
}
