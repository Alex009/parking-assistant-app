package ru.alex009.apps.parking.assistant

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

@Composable fun JourneyPage(copy: Copy, p: LearningProgress, today: String, open: (Lesson, Boolean) -> Unit, own: () -> Unit) {
    val chapter = p.chapter; val next = remember(p.nextRoute) { campaignLesson(p.nextRoute) }
    var history by remember { mutableStateOf<Int?>(null) }
    var basics by remember { mutableStateOf(false) }
    PageTitle(copy.t("One neighborhood\nat a time.", "Квартал за\nкварталом."), copy.t("A small stretch ahead. A growing story behind you.", "Впереди — небольшой маршрут. Позади — твои победы."))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniScore("${p.xp} XP", copy.t("experience", "опыт"), Modifier.weight(1f))
        MiniScore("${p.routeStars} ★", copy.t("route stars", "звёзды пути"), Modifier.weight(1f))
        MiniScore("${p.routeCompleted}", copy.t("parks mastered", "задач пройдено"), Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().clip(Rounded).background(Ink).padding(18.dp)) {
        Eyebrow("${campaignTitle(chapter, copy)} · ${chapterName(chapter, copy)}", BrightMint)
        Spacer(Modifier.height(9.dp)); Text(copy.title(next), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp)); Text(copy.t("${(p.nextRoute % 10) + 1} of 10 nearby stops. A new block opens at the checkpoint.",
            "Задача ${(p.nextRoute % 10) + 1} из 10. Новый квартал откроется на чекпоинте."), color = Color(0xFFBCD0DB), fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(14.dp)); Primary(copy.t("Continue the route", "Продолжить маршрут")) { open(next, p.nextRoute < 10) }
    }
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick = own, Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = SmallRounded) {
        Text(copy.t("Need to understand your parking spot?", "Нужно разобраться со своей парковкой?"), fontSize = 13.sp)
    }
    Spacer(Modifier.height(22.dp)); Eyebrow(copy.t("YOUR CURRENT BLOCK", "ТВОЙ ТЕКУЩИЙ КВАРТАЛ")); Spacer(Modifier.height(12.dp))
    val current = remember(chapter) { (0 until 10).map { campaignLesson(chapter * 10 + it) } }
    current.forEachIndexed { offset, level ->
        // Paired bends make a compact route; every stop remains a real accessible button.
        val indent = when (offset % 4) { 1,2 -> 30.dp; else -> 0.dp }
        Row(Modifier.fillMaxWidth().padding(start = indent, end = 30.dp - indent), verticalAlignment = Alignment.CenterVertically) {
            LevelStop(chapter * 10 + offset, level, p.best[level.id] ?: 0, copy, offset == p.nextRoute % 10) { open(level, chapter == 0) }
        }
        if (offset < 9) Text("│", color = Color(0xFFB8D9CF), fontSize = 18.sp, modifier = Modifier.padding(start = 30.dp + indent))
    }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().clip(SmallRounded).background(Color(0xFFE0F2EB)).padding(16.dp)) {
        Text(copy.t("A checkpoint, then a new neighborhood", "Чекпоинт — и новый район"), color = Mint, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp)); Text(copy.t("Finish these ten stops to reveal the next stretch. Your previous blocks stay in your travel journal.",
            "Пройди эти десять задач — и откроется следующий маршрут. Всё пройденное останется в дневнике пути."), fontSize = 12.sp, lineHeight = 18.sp, color = Ink)
    }
    if (chapter > 0) {
        Spacer(Modifier.height(24.dp)); Eyebrow(copy.t("YOUR TRAVEL JOURNAL", "ДНЕВНИК ТВОЕГО ПУТИ"))
        for (c in chapter - 1 downTo 0) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Color.White).clickable { history = if (history == c) null else c }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Mint, fontSize = 24.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("${campaignTitle(c, copy)} · ${chapterName(c, copy)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(copy.t("10 stops completed · tap to revisit", "10 задач пройдено · нажми, чтобы вспомнить"), color = Muted, fontSize = 11.sp)
                }
                Text("${(0 until 10).sumOf { p.best["route1-${c * 10 + it}"] ?: 0 }} ★", color = Mint, fontWeight = FontWeight.Bold)
            }
            if (history == c) repeat(10) { offset -> val level = remember(c, offset) { campaignLesson(c * 10 + offset) }
                Spacer(Modifier.height(6.dp)); LevelStop(c * 10 + offset, level, p.best[level.id] ?: 0, copy, false) { open(level, false) }
            }
        }
    }
    Spacer(Modifier.height(24.dp)); DailyCard(copy, p, today) { open(dailyLesson(today), false) }
    TextButton(onClick = { basics = !basics }, Modifier.fillMaxWidth()) { Text(copy.t("Basic lessons and free practice", "Базовые уроки и свободная практика")) }
    if (basics) lessons().forEach { LessonRow(it, copy, p.best[it.id] ?: 0) { open(it, true) }; Spacer(Modifier.height(6.dp)) }
}
@Composable private fun MiniScore(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(SmallRounded).background(Color.White).padding(12.dp)) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 21.sp, maxLines = 1)
        Text(label, fontSize = 10.sp, lineHeight = 14.sp, color = Muted)
    }
}
@Composable private fun LevelStop(index: Int, lesson: Lesson, stars: Int, copy: Copy, next: Boolean, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(SmallRounded).background(if (next) Color(0xFFE0F2EB) else Color.White).clickable(onClick = open).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(if (stars > 0 || next) Mint else Paper), Alignment.Center) {
            Text(if (stars > 0) "✓" else "${index + 1}", color = if (stars > 0 || next) Color.White else Muted, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(copy.title(lesson), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (stars > 0) "★".repeat(stars) + "☆".repeat(3 - stars) else if (next) copy.t("Your next small win", "Твоя следующая победа") else copy.t("Try when you are ready", "Попробуй, когда захочешь"), fontSize = 11.sp, color = Mint)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}
@Composable fun MilestoneDialog(copy: Copy, p: LearningProgress, accept: () -> Unit) {
    AlertDialog(onDismissRequest = accept, shape = Rounded, title = { Column {
        Text("✦  ✦  ✦", color = Mint, fontSize = 32.sp); Spacer(Modifier.height(12.dp))
        Text(copy.t("A whole block. You did it!", "Целый квартал. Ты справился!"), fontWeight = FontWeight.Bold, fontSize = 26.sp)
    } }, text = { Column {
        Text(copy.t("Ten different situations are behind you. That's something to be proud of.", "Позади десять разных ситуаций. Есть чем гордиться."), lineHeight = 23.sp)
        Spacer(Modifier.height(14.dp)); Text(copy.t("Next: ${chapterName(p.chapter, copy)}. Ten new stops, a little more variety. Your entire journey is saved.",
            "Дальше — «${chapterName(p.chapter, copy)}». Ещё десять задач и новые ситуации. Весь твой путь сохранён."), color = Muted, lineHeight = 21.sp)
    } }, confirmButton = { Column(Modifier.fillMaxWidth().padding(12.dp)) { Primary(copy.t("Reveal the next block", "Открыть следующий квартал"), onClick = accept) } })
}
