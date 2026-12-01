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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner

val Rounded = RoundedCornerShape(24.dp)
val SmallRounded = RoundedCornerShape(16.dp)
private val AppColors = lightColors(primary = Mint, primaryVariant = Ink, secondary = BrightMint,
    background = Paper, surface = Color.White, onPrimary = Color.White, onSurface = Ink, onBackground = Ink)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(startLesson: String? = null, startLanguage: String? = null, startPage: String? = null) {
    var language by remember { mutableStateOf(startLanguage ?: readPreference("language") ?: systemLanguage()) }
    val copy = Copy(language)
    var progress by remember { mutableStateOf(LearningProgress.decode(readPreference("progress"))) }
    var page by remember { mutableStateOf(startPage ?: "learn") }
    var libraryRevision by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf((campaignIndex(startLesson.orEmpty())?.let { campaignLesson(it) } ?: lessons().find { it.id == startLesson })?.let { it to true }) }
    var showCity by remember { mutableStateOf(false) }
    var viewedCity by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(progress.chapter) { viewedCity = null }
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
                HandleBack(request != null || page != "learn" || viewedCity != null) { if(request != null) selected = null else { page = "learn"; viewedCity = null } }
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
                    if (page != "custom") Header(copy, if(page == "learn") ({ showCity = true }) else null) { settings = true }
                    if (page == "custom") Box(Modifier.weight(1f).fillMaxWidth()) {
                        SituationEditor(copy, libraryRevision, onLibraryShown = { libraryRevision = 0 }) { lesson, hints -> selected = lesson to hints }
                    } else key(page) {
                        val journeyScroll = rememberScrollState()
                        var viewportHeight by remember { mutableStateOf(0) }
                        Column(Modifier.weight(1f).onSizeChanged { viewportHeight = it.height }.verticalScroll(journeyScroll).padding(horizontal = 20.dp)) {
                            when (page) {
                                "progress" -> ProgressPage(copy, progress, today) { selected = it to false }
                                "practice" -> PracticePage(copy, progress, today) { lesson, hints -> selected = lesson to hints }
                                else -> JourneyPage(copy, progress, today, open = { lesson, hints -> selected = lesson to hints }, own = { page = "custom" }, scroll = journeyScroll, viewportHeight = viewportHeight, viewedChapter = viewedCity, viewChapter = { viewedCity = it }, showCity = { showCity = true })
                            }; Spacer(Modifier.height(24.dp))
                        }
                    }
                    AppNavigation(copy, page) { page = it }
                }
                if (request == null && progress.chapter > progress.celebratedChapter) MilestoneDialog(copy, progress) {
                    progress = progress.copy(celebratedChapter = progress.chapter); writePreference("progress", progress.encode())
                }
                if (request == null && showCity) CityAtlas(copy, progress, close = { showCity = false }) {
                    viewedCity = it; showCity = false; page = "learn"
                }
                if (settings) AlertDialog(onDismissRequest = { settings = false },
                    title = { Text(copy.t("Settings", "Настройки"), fontWeight = FontWeight.Bold) },
                    text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Language / Язык", color = Muted)
                        FlowRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("en" to "English", "ru" to "Русский").forEach { (code, name) ->
                                OutlinedButton(onClick = { language = code; writePreference("language", code) }) { Text(if (language == code) "✓ $name" else name) }
                            }
                        }
                        Spacer(Modifier.height(12.dp)); Text("parking-assistant@icerock.dev", fontSize = 12.sp, color = Muted)
                        TextButton(onClick = { confirmReset = true }) { Text(copy.t("Reset progress…", "Сбросить прогресс…")) }
                    } }, confirmButton = { TextButton(onClick = { settings = false }) { Text(copy.t("Done", "Готово")) } })
                if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text(copy.t("Start fresh?", "Начать сначала?")) },
                    text = { Text(copy.t("This removes your lesson results and practice history on this device.", "Результаты уроков и история практики на этом устройстве будут удалены.")) },
                    confirmButton = { TextButton(onClick = { progress = LearningProgress(); writePreference("progress", progress.encode()); confirmReset = false }) { Text(copy.t("Reset", "Сбросить")) } },
                    dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(copy.t("Cancel", "Отмена")) } })
                ParkingLinkInbox.pending?.let { incoming -> key(incoming.sequence) {
                    val library = remember(incoming.sequence) { ParkingLibrary.decode(readPreference("customLibrary")) }
                    ParkingImportDialog(incoming, library, copy, close = { ParkingLinkInbox.dismiss(incoming.sequence) }) { parking ->
                        val latest = ParkingLibrary.decode(readPreference("customLibrary"))
                        if (latest.findShared(parking) == null) writePreference("customLibrary", latest.save(parking.name, parking.draft).encode())
                        selected = null; page = "custom"; libraryRevision++
                        ParkingLinkInbox.dismiss(incoming.sequence)
                    }
                } }
            }
        }
    }
}
@Composable private fun Header(copy: Copy, onCity: (() -> Unit)?, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Ink), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(24.dp,28.dp)) {
                val path=Path().apply { moveTo(size.width*.23f,size.height*.93f);lineTo(size.width*.23f,size.height*.12f)
                    lineTo(size.width*.56f,size.height*.12f);cubicTo(size.width*.98f,size.height*.12f,size.width*.98f,size.height*.58f,size.width*.56f,size.height*.58f)
                    lineTo(size.width*.23f,size.height*.58f) }
                drawPath(path,BrightMint,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
            }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            ActionLabel("Parking Coach", "Parking", fontSize=17.sp)
        }
        if(onCity != null) IconButton(onClick = onCity) { Icon(Icons.Default.Place, copy.t("My city", "Мой город"), tint = Mint) }
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, copy.t("Settings and language", "Настройки и язык"), tint = Muted) }
    }
}
@Composable fun Eyebrow(text: String, color: Color = Mint) {
    Text(text.uppercase(), color = color, fontSize = 10.sp, lineHeight=14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
}
@Composable fun PageTitle(text: String, subtitle: String = "") {
    Text(text, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
    if (subtitle.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(subtitle, color = Muted, fontSize = 14.sp, lineHeight = 21.sp) }
    Spacer(Modifier.height(22.dp))
}
@Composable fun Primary(text: String, modifier: Modifier = Modifier, compactText: String = text, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), shape = SmallRounded,
        elevation = ButtonDefaults.elevation(0.dp, 0.dp), contentPadding = PaddingValues(14.dp)) {
        ActionLabel(text, compactText, Modifier.weight(1f, fill=false))
        Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
    }
}
