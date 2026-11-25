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
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner

val Rounded = RoundedCornerShape(24.dp)
val SmallRounded = RoundedCornerShape(16.dp)
private val AppColors = lightColors(primary = Mint, primaryVariant = Ink, secondary = BrightMint,
    background = Paper, surface = Color.White, onPrimary = Color.White, onSurface = Ink, onBackground = Ink)

@Composable
fun App(startLesson: String? = null, startLanguage: String? = null, startPage: String? = null) {
    var language by remember { mutableStateOf(startLanguage ?: readPreference("language") ?: systemLanguage()) }
    val copy = Copy(language)
    var progress by remember { mutableStateOf(LearningProgress.decode(readPreference("progress"))) }
    var page by remember { mutableStateOf(startPage ?: "learn") }
    var selected by remember { mutableStateOf((campaignIndex(startLesson.orEmpty())?.let { campaignLesson(it) } ?: lessons().find { it.id == startLesson })?.let { it to true }) }
    var settings by remember { mutableStateOf(false) }; var confirmReset by remember { mutableStateOf(false) }
    var today by remember { mutableStateOf(localDay()) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) today = localDay() }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer) }
    }
    MaterialTheme(colors = AppColors) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                val request = selected
                HandleBack(request != null || page != "learn") { if(request != null) selected = null else page = "learn" }
                if (request != null) key(request.first.id) {
                    DrivingScreen(request.first, copy, request.second, onBack = { selected = null }, onEdit = { selected = null; page = "custom" }, onComplete = { stars ->
                        progress = progress.record(request.first, stars, localDay()); writePreference("progress", progress.encode())
                    }, onNext = {
                        val route = campaignIndex(request.first.id)
                        if (route != null) {
                            val next = route + 1
                            selected = if (next / 10 == route / 10) campaignLesson(next) to (next < 10) else null
                        } else {
                            val all = lessons(); val index = all.indexOfFirst { it.id == request.first.id }
                            selected = if (index in 0 until all.lastIndex) all[index + 1] to true else null
                            if (request.first.custom) page = "custom"
                        }
                    })
                } else Column(Modifier.fillMaxSize()) {
                    if (page != "custom") Header(copy) { settings = true }
                    if (page == "custom") Box(Modifier.weight(1f).fillMaxWidth()) {
                        SituationEditor(copy) { lesson, hints -> selected = lesson to hints }
                    } else key(page) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                            when (page) {
                                "progress" -> ProgressPage(copy, progress, today) { selected = it to false }
                                "practice" -> PracticePage(copy, progress, today) { lesson, hints -> selected = lesson to hints }
                                else -> JourneyPage(copy, progress, today, open = { lesson, hints -> selected = lesson to hints }, own = { page = "custom" })
                            }; Spacer(Modifier.height(24.dp))
                        }
                    }
                    BottomNavigation(backgroundColor = Color.White, contentColor = Ink, elevation = 0.dp) {
                        listOf(Triple("learn", Icons.Default.Home, copy.t("Journey", "Путь")),
                            Triple("custom", Icons.Default.Edit, copy.t("My parking", "Моя парковка")),
                            Triple("progress", Icons.Default.Star, copy.t("Progress", "Прогресс"))).forEach { item ->
                            BottomNavigationItem(selected = page == item.first, onClick = { page = item.first },
                                selectedContentColor = Mint, unselectedContentColor = Muted,
                                icon = { Icon(item.second, null) }, label = { Text(item.third) })
                        }
                    }
                }
                if (request == null && progress.chapter > progress.celebratedChapter) MilestoneDialog(copy, progress) {
                    progress = progress.copy(celebratedChapter = progress.chapter); writePreference("progress", progress.encode())
                }
                if (settings) AlertDialog(onDismissRequest = { settings = false },
                    title = { Text(copy.t("Make yourself at home", "Как тебе удобнее"), fontWeight = FontWeight.Bold) },
                    text = { Column {
                        Text("Language / Язык", color = Muted)
                        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("en" to "English", "ru" to "Русский").forEach { (code, name) ->
                                OutlinedButton(onClick = { language = code; writePreference("language", code) }) { Text(if (language == code) "✓ $name" else name) }
                            }
                        }
                        Text(copy.t("Always free. No ads. No account. Works offline. Your progress stays on this device.",
                            "Всегда бесплатно. Без рекламы и аккаунта. Работает офлайн. Прогресс хранится на этом устройстве."), lineHeight = 21.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(copy.t("Understand the geometry here. Practice real-world techniques with your instructor.",
                            "Изучай здесь геометрию манёвра. Приёмы для реальной машины отрабатывай с инструктором."), color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp)); Text("parking-assistant@icerock.dev", fontSize = 12.sp, color = Muted)
                        TextButton(onClick = { confirmReset = true }) { Text(copy.t("Reset progress…", "Сбросить прогресс…")) }
                    } }, confirmButton = { TextButton(onClick = { settings = false }) { Text(copy.t("Done", "Готово")) } })
                if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text(copy.t("Start fresh?", "Начать сначала?")) },
                    text = { Text(copy.t("This removes your lesson results and practice history on this device.", "Результаты уроков и история практики на этом устройстве будут удалены.")) },
                    confirmButton = { TextButton(onClick = { progress = LearningProgress(); writePreference("progress", progress.encode()); confirmReset = false }) { Text(copy.t("Reset", "Сбросить")) } },
                    dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(copy.t("Cancel", "Отмена")) } })
            }
        }
    }
}
@Composable private fun Header(copy: Copy, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Ink), contentAlignment = Alignment.Center) {
            Text("P", color = BrightMint, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text("Parking Coach", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(copy.t("FREE · OFFLINE · AT YOUR PACE", "БЕСПЛАТНО · ОФЛАЙН · БЕЗ СПЕШКИ"), color = Muted, fontSize = 9.sp, lineHeight=13.sp, letterSpacing = .5.sp)
        }
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, copy.t("Settings and language", "Настройки и язык"), tint = Muted) }
    }
}
@Composable fun Eyebrow(text: String, color: Color = Mint) {
    Text(text.uppercase(), color = color, fontSize = 10.sp, lineHeight=14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
}
@Composable fun PageTitle(text: String, subtitle: String) {
    Text(text, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
    Spacer(Modifier.height(8.dp)); Text(subtitle, color = Muted, fontSize = 14.sp, lineHeight = 21.sp); Spacer(Modifier.height(22.dp))
}
@Composable fun Primary(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), shape = SmallRounded,
        elevation = ButtonDefaults.elevation(0.dp, 0.dp), contentPadding = PaddingValues(14.dp)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
    }
}
