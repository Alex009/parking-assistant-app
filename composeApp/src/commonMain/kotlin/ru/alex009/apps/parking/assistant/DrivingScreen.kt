package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

@Composable fun DrivingScreen(lesson: Lesson, copy: Copy, hintsInitially: Boolean, onBack: () -> Unit,
    onComplete: (Int) -> Unit, onNext: () -> Unit) {
    val session = remember { DriveSession(lesson, hintsInitially) }; val latestFinish by rememberUpdatedState(onComplete)
    val largeFont = LocalDensity.current.fontScale > 1.15f
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, session) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) { session.direction = 0; session.demoPlaying = false } }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer); session.direction = 0 }
    }
    LaunchedEffect(session) {
        var previous = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }; val dt = ((now - previous) / 1_000_000_000f).coerceIn(0f, .045f); previous = now
            session.tick(dt, latestFinish)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, copy.t("Back to lessons", "К урокам")) }
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Eyebrow(if (lesson.number == 0) copy.t("DAILY PRACTICE", "ПРАКТИКА ДНЯ") else copy.t("LESSON ${lesson.number} OF 6", "УРОК ${lesson.number} ИЗ 6"))
                Text(copy.title(lesson), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { session.reset() }) { Icon(Icons.Default.Refresh, copy.t("Restart attempt", "Начать заново"), tint = Muted) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val compactControls = maxWidth <= 360.dp || largeFont
            if (maxWidth > maxHeight && maxWidth > 520.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        HintPanel(lesson, session, copy)
                        MapPanel(lesson, session, copy, Modifier.weight(1f).fillMaxWidth())
                    }
                    Column(Modifier.width(300.dp).verticalScroll(rememberScrollState())) { Controls(session, copy, compact = true) }
                }
            } else Column(Modifier.fillMaxSize()) {
                HintPanel(lesson, session, copy)
                MapPanel(lesson, session, copy, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp))
                Controls(session, copy, compact = compactControls)
            }
        }
    }
    if (session.complete) AlertDialog(onDismissRequest = { }, shape = Rounded,
        title = { Column {
            Text("★".repeat(session.stars) + "☆".repeat(3 - session.stars), color = Mint, fontSize = 32.sp, letterSpacing = 5.sp)
            Spacer(Modifier.height(12.dp)); Text(copy.t("You parked it!", "Получилось!"), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        } }, text = { Column {
            Text(copy.t("${copy.title(lesson)} — complete.", "${copy.title(lesson)} — пройдено."), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp)); Text(copy.t("Direction changes: ${session.changes}\nContacts: ${session.hits}", "Смен направления: ${session.changes}\nКасаний: ${session.hits}"), lineHeight = 23.sp)
            Spacer(Modifier.height(12.dp)); Text(copy.t(
                if (session.hits > 0) "Good recovery. Try again for a contact-free park." else if (session.usedHints) "Now try the same maneuver without hints." else "Great control. Try a different maneuver next.",
                if (session.hits > 0) "Ты исправил ошибку. Попробуй ещё раз без касаний." else if (session.usedHints) "Теперь попробуй этот же манёвр без подсказок." else "Отличный контроль. Попробуй другой манёвр."), color = Muted, lineHeight = 21.sp)
        } }, confirmButton = { Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Primary(copy.t(if (lesson.number in 1..5) "Next lesson" else "Back to lessons", if (lesson.number in 1..5) "Следующий урок" else "К урокам"), onClick = onNext)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onBack) { Text(copy.t("Home", "Главная")) }
                TextButton(onClick = { session.hints = false; session.reset() }) { Text(copy.t("Try again", "Повторить")) }
            }
        } })
}
@Composable private fun MapPanel(lesson: Lesson, s: DriveSession, copy: Copy, modifier: Modifier) {
    Box(modifier.clip(Rounded)) {
        ParkingMap(lesson, s.pose, s.steering, s.hints || s.demonstration, s.trail, s.contact,
            modifier = Modifier.fillMaxSize(), impact = s.impact?.point, description = copy.t("Parking map. Your car is mint green. Park fully in the outlined green space.", "Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону."))
        Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape).background(Ink.copy(alpha = .9f)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(BrightMint)); Spacer(Modifier.width(6.dp))
            Text(copy.t(if (s.demonstration) "DEMONSTRATION" else "YOUR TURN", if (s.demonstration) "ПОКАЗ МАНЁВРА" else "ТВОЯ ПОПЫТКА"), color = Color.White, fontSize = 9.sp, letterSpacing = .8.sp)
        }
        Text(copy.t("1 m · top view", "1 м · вид сверху"), color = Color(0xFFBCD0DB), fontSize = 9.sp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 18.dp))
        if (lesson.goal.contains(s.pose) && !s.demonstration && s.distance > .5f) Text(copy.t("Release to finish ✓", "Отпусти кнопку для завершения ✓"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp).clip(CircleShape).background(BrightMint).padding(10.dp))
    }
}
@Composable private fun HintPanel(lesson: Lesson, s: DriveSession, copy: Copy) {
    val stage = if (s.demonstration) lesson.route[s.demoIndex.toInt()].stage else if (s.hints) s.guidedStage else lesson.nearestStage(s.pose)
    val warning = s.contact || s.boundary
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(SmallRounded).background(if (warning) Color(0xFFFFE9DF) else Color.White).padding(12.dp)) {
        Eyebrow(when {
            s.contact -> copy.t("CONTACT · LET'S FIX IT", "КАСАНИЕ · ДАВАЙ ИСПРАВИМ")
            s.boundary -> copy.t("EDGE OF THE PRACTICE AREA", "КРАЙ ПЛОЩАДКИ")
            s.demonstration -> copy.t("WATCH THE WHEEL AND FRONT CORNERS", "СЛЕДИ ЗА РУЛЁМ И УГЛАМИ МАШИНЫ")
            s.checkpoint -> copy.t("TURNING POINT · PAUSE AND ADJUST", "ТОЧКА ПОВОРОТА · СМЕНИ ПОЛОЖЕНИЕ РУЛЯ")
            s.hints -> copy.t("STEP ${stage + 1} / ${lesson.steps.size}", "ШАГ ${stage + 1} / ${lesson.steps.size}")
            else -> copy.t("INDEPENDENT PRACTICE", "САМОСТОЯТЕЛЬНАЯ ПРАКТИКА")
        }, if (warning) Color(0xFF9A4628) else Mint)
        Spacer(Modifier.height(5.dp))
        Text(when {
            s.contact -> contactExplanation(s.impact, copy)
            s.boundary -> copy.t("Rewind or restart to return to the practice area.", "Откати назад или начни заново, чтобы вернуться на площадку.")
            s.demonstration && !s.demoPlaying && s.demoIndex >= lesson.route.lastIndex -> copy.t("That's the whole maneuver. Ready to try?", "Вот и весь манёвр. Попробуешь сам?")
            s.hints || s.demonstration -> copy.step(lesson.steps[stage])
            else -> copy.t("Park fully in the green space, straighten up and release the drive button.", "Встань целиком в зелёную зону, выровняйся и отпусти кнопку движения.")
        }, color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
private fun contactExplanation(impact: ContactInfo?, copy: Copy): String {
    val corner = when (impact?.corner) {
        0 -> copy.t("Front left", "Передний левый угол")
        1 -> copy.t("Front right", "Передний правый угол")
        2 -> copy.t("Rear right", "Задний правый угол")
        3 -> copy.t("Rear left", "Задний левый угол")
        else -> copy.t("Car", "Кузов")
    }
    return copy.t("$corner touched an obstacle. Rewind and leave more turning room.",
        "$corner задел ${if (impact?.car == true) "машину" else "бордюр"}. Откати и оставь больше места для поворота.")
}
@Composable private fun Controls(s: DriveSession, copy: Copy, compact: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(12.dp).clip(Rounded).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp)) {
        if (s.demonstration) {
            Slider(s.demoIndex, onValueChange = { s.demoPlaying = false; s.seek(it) }, valueRange = 0f..s.lesson.route.lastIndex.toFloat(), modifier = Modifier.semantics { contentDescription = copy.t("Demonstration timeline", "Ход демонстрации") })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (s.demoIndex >= s.lesson.route.lastIndex) s.seek(0f); s.demoPlaying = !s.demoPlaying }) { Text(copy.t(if (s.demoPlaying) "Pause" else "Play", if (s.demoPlaying) "Пауза" else "Смотреть")) }
                Primary(copy.t("Your turn", "Попробовать"), Modifier.weight(1f)) { s.reset() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { s.demo() }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(17.dp)); Text(copy.t("Show me", "Покажи"), fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f)); Text(copy.t("Hints", if (compact) "Помощь" else "Подсказки"), fontSize = 12.sp, color = Muted)
                Switch(s.hints, onCheckedChange = { s.hints = it; if (it) s.usedHints = true }, modifier = Modifier.semantics { contentDescription = copy.t("Show path and step hints", "Показывать траекторию и шаги") })
                TextButton(onClick = { s.undo() }, enabled = s.distance > 0f || s.contact || s.boundary, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(copy.t("Rewind", if (compact) "Откат" else "Откатить"), fontSize = 12.sp, maxLines = 1) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(copy.t("STEERING", "РУЛЬ"), fontSize = 9.sp, color = Muted, letterSpacing = .8.sp)
                Spacer(Modifier.weight(1f))
                Text(when { s.steering < -.08 -> copy.t("← Left", "← Влево"); s.steering > .08 -> copy.t("Right →", "Вправо →"); else -> copy.t("Straight", "Прямо") }, color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { s.steering = 0f }, modifier = Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 10.dp)) { Text(copy.t("Center", "Выровнять"), fontSize = 11.sp) }
            }
            Slider(s.steering, onValueChange = { s.steering = if (abs(it) < .045f) 0f else it }, valueRange = -1f..1f,
                modifier = Modifier.fillMaxWidth().height(36.dp).semantics { contentDescription = copy.t("Steering wheel: left to right", "Руль: от упора влево до упора вправо") })
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DriveButton(copy.t("REVERSE", "НАЗАД"), Icons.Default.KeyboardArrowDown, -1, s, Modifier.weight(1f))
                DriveButton(copy.t("FORWARD", "ВПЕРЁД"), Icons.Default.KeyboardArrowUp, 1, s, Modifier.weight(1f))
            }
            Text(copy.t("Hold to move · release to stop", "Удерживай для движения · отпусти для остановки"), Modifier.fillMaxWidth().padding(vertical = 7.dp), fontSize = 10.sp, lineHeight = if (compact) 14.sp else 24.sp, color = Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
@Composable private fun DriveButton(label: String, icon: ImageVector, direction: Int, s: DriveSession, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }; val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) { s.checkpoint = false; s.direction = direction } else if (s.direction == direction) s.direction = 0 }
    DisposableEffect(Unit) { onDispose { if (s.direction == direction) s.direction = 0 } }
    Button(onClick = { }, interactionSource = interaction, enabled = !s.contact && !s.boundary && !s.complete,
        modifier = modifier.heightIn(min = 54.dp).semantics {
            contentDescription = label
            customActions = listOf(CustomAccessibilityAction(label) { s.nudge(direction); true })
        }, shape = SmallRounded, colors = ButtonDefaults.buttonColors(backgroundColor = if (direction < 0) Ink else Mint, contentColor = Color.White), elevation = ButtonDefaults.elevation(0.dp, 0.dp)) {
        Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
