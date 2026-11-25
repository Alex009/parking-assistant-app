package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.geometry.Offset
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
    onComplete: (Int) -> Unit, onNext: () -> Unit, onEdit: (() -> Unit)? = null) {
    val session = remember { DriveSession(lesson, hintsInitially) }; val latestFinish by rememberUpdatedState(onComplete)
    val largeFont = LocalDensity.current.fontScale > 1.15f
    var options by remember { mutableStateOf(false) }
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val readablePortrait=LocalDensity.current.fontScale>=1.5f && maxWidth<520.dp
    val accessibleScroll=rememberScrollState()
    var mapTop by remember { mutableStateOf(0f) }
    LaunchedEffect(readablePortrait,mapTop) { if(readablePortrait && mapTop>0) accessibleScroll.scrollTo(mapTop.toInt()) }
    Column(Modifier.fillMaxSize().then(if(readablePortrait) Modifier.verticalScroll(accessibleScroll) else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, copy.t("Back to lessons", "К урокам")) }
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Eyebrow(if (lesson.custom) copy.t("YOUR OWN SITUATION", "ТВОЯ СИТУАЦИЯ") else if (campaignIndex(lesson.id) != null) copy.t("BLOCK ${campaignIndex(lesson.id)!! / 10 + 1} · ${campaignIndex(lesson.id)!! % 10 + 1}/10", "КВАРТАЛ ${campaignIndex(lesson.id)!! / 10 + 1} · ${campaignIndex(lesson.id)!! % 10 + 1}/10") else if (lesson.number == 0) copy.t("DAILY PRACTICE", "ПРАКТИКА ДНЯ") else copy.t("LESSON ${lesson.number} OF 6", "УРОК ${lesson.number} ИЗ 6"))
                Text(copy.title(lesson), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = Int.MAX_VALUE)
            }
            Box {
                IconButton(onClick={options=true}) {Icon(Icons.Default.MoreVert,copy.t("Driving options and hints","Управление и подсказки"),tint=Muted)}
                DropdownMenu(expanded=options,onDismissRequest={options=false}) {
                    DropdownMenuItem(onClick={options=false;if(lesson.steps.isNotEmpty())session.demo()else onEdit?.invoke()}) {Text(copy.t(if(lesson.steps.isNotEmpty())"Show maneuver"else"Edit layout",if(lesson.steps.isNotEmpty())"Показать манёвр"else"Изменить схему"))}
                    DropdownMenuItem(onClick={options=false;session.hints=!session.hints;if(session.hints)session.usedHints=true}) {Text(copy.t(if(session.hints)"Turn hints off"else"Turn hints on",if(session.hints)"Выключить помощь"else"Включить помощь"))}
                    DropdownMenuItem(onClick={options=false;session.undo()},enabled=session.distance>0||session.contact||session.boundary) {Text(copy.t("Rewind", "Откатить попытку"))}
                    DropdownMenuItem(onClick={options=false;session.slow=!session.slow}) {Text(copy.t(if(session.slow)"Normal pace"else"Precision pace",if(session.slow)"Обычная скорость"else"Очень медленная скорость"))}
                    DropdownMenuItem(onClick={options=false;session.reset()}) {Text(copy.t("Restart attempt", "Начать заново"))}
                }
            }
        }
        if(readablePortrait) {
            HintPanel(lesson,session,copy)
            MapPanel(lesson,session,copy,Modifier.fillMaxWidth().height(180.dp).padding(horizontal=12.dp).onGloballyPositioned { mapTop=it.positionInParent().y })
            DrivingControls(session,copy,compact=true,onFindPlan=if(lesson.custom) onEdit else null)
        } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val compactControls = maxWidth <= 360.dp || largeFont
            if (maxWidth > maxHeight && maxWidth > 520.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        HintPanel(lesson, session, copy)
                        MapPanel(lesson, session, copy, Modifier.weight(1f).fillMaxWidth())
                    }
                    Column(Modifier.width(300.dp).verticalScroll(rememberScrollState())) { DrivingControls(session, copy, compact = true, onFindPlan = if (lesson.custom) onEdit else null) }
                }
            } else Column(Modifier.fillMaxSize()) {
                HintPanel(lesson, session, copy)
                MapPanel(lesson, session, copy, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp))
                DrivingControls(session, copy, compact = compactControls, onFindPlan = if (lesson.custom) onEdit else null)
            }
        }
    }
    }
    if (session.complete) AlertDialog(onDismissRequest = { }, shape = Rounded,
        title = { Column {
            Row(Modifier.semantics { contentDescription=copy.t("${session.stars} of 3 stars", "Звёзд: ${session.stars} из 3") },horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                repeat(3) { Icon(Icons.Default.Star,null,Modifier.size(32.dp),tint=if(it<session.stars) Mint else Muted.copy(alpha=.35f)) }
            }
            Spacer(Modifier.height(12.dp)); Text(copy.t("You parked it!", "Получилось!"), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        } }, text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(copy.t("${copy.title(lesson)} — complete.", "${copy.title(lesson)} — пройдено."), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp)); Text(copy.t("Direction changes: ${session.changes}\nContacts: ${session.hits}", "Смен направления: ${session.changes}\nКасаний: ${session.hits}"), lineHeight = 23.sp)
            Spacer(Modifier.height(12.dp)); Text(copy.t(
                if (session.hits > 0) "Good recovery. Try again for a contact-free park." else if (session.usedHints) "Now try the same maneuver without hints." else "Great control. Try a different maneuver next.",
                if (session.hits > 0) "Ты исправил ошибку. Попробуй ещё раз без касаний." else if (session.usedHints) "Теперь попробуй этот же манёвр без подсказок." else "Отличный контроль. Попробуй другой манёвр."), color = Muted, lineHeight = 21.sp)
        } }, confirmButton = { Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Primary(copy.t(if (campaignIndex(lesson.id) != null && campaignIndex(lesson.id)!! % 10 == 9) "To the checkpoint" else if (campaignIndex(lesson.id) != null) "Next stop" else if (lesson.number in 1..5) "Next lesson" else "Back to lessons", if (campaignIndex(lesson.id) != null && campaignIndex(lesson.id)!! % 10 == 9) "К чекпоинту" else if (campaignIndex(lesson.id) != null) "Следующая задача" else if (lesson.number in 1..5) "Следующий урок" else "К урокам"), compactText=copy.t("Continue", "Дальше"), onClick = onNext)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onBack) { Text(copy.t("Home", "Главная")) }
                TextButton(onClick = { session.hints = false; session.reset() }) { Text(copy.t("Try again", "Повторить")) }
            }
        } })
}
@Composable private fun MapPanel(lesson: Lesson, s: DriveSession, copy: Copy, modifier: Modifier) {
    var camera by remember(lesson.id) { mutableStateOf(MapCamera.fit(lesson)) }
    var pixels by remember { mutableStateOf(IntSize(1, 1)) }
    Box(modifier.clip(Rounded).onSizeChanged { pixels = it }) {
        ParkingMap(lesson, s.pose, s.steering, s.hints || s.demonstration, s.trail, s.contact,
            camera = camera, modifier = Modifier.fillMaxSize().pointerInput(lesson.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val t = mapTransform(lesson, pixels.width.toFloat(), pixels.height.toFloat(), camera)
                    camera = camera.copy(x = camera.x - pan.x / t.scale, y = camera.y - pan.y / t.scale, zoom = (camera.zoom * zoom).coerceIn(.4f, 4f))
                }
            }, impact = s.impact?.point, description = copy.t("Parking map. Your car is mint green. Park fully in the outlined green space.", "Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону."))
        Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape).background(Ink.copy(alpha = .9f)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(BrightMint)); Spacer(Modifier.width(6.dp))
            Text(copy.t(if (s.demonstration) "DEMONSTRATION" else "YOUR TURN", if (s.demonstration) "ПОКАЗ МАНЁВРА" else "ТВОЯ ПОПЫТКА"), color = Color.White, fontSize = 9.sp, letterSpacing = .8.sp)
        }
        Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            MapButton("+", copy.t("Zoom in", "Приблизить")) { camera = camera.copy(zoom = (camera.zoom * 1.3f).coerceAtMost(4f)) }
            Spacer(Modifier.width(4.dp)); MapButton("⊙", copy.t("Fit layout", "Вся схема")) { camera = MapCamera.fit(lesson) }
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
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
        Eyebrow(when {
            s.contact -> copy.t("CONTACT · LET'S FIX IT", "КАСАНИЕ · ДАВАЙ ИСПРАВИМ")
            s.boundary -> copy.t("EDGE OF THE PRACTICE AREA", "КРАЙ ПЛОЩАДКИ")
            s.demonstration -> copy.t("WATCH THE WHEEL AND FRONT CORNERS", "СЛЕДИ ЗА РУЛЁМ И УГЛАМИ МАШИНЫ")
            s.checkpoint -> copy.t("TURNING POINT · PAUSE AND ADJUST", "ТОЧКА ПОВОРОТА · СМЕНИ ПОЛОЖЕНИЕ РУЛЯ")
            s.hints && lesson.steps.isNotEmpty() -> copy.t("STEP ${stage + 1} / ${lesson.steps.size}", "ШАГ ${stage + 1} / ${lesson.steps.size}")
            else -> copy.t("INDEPENDENT PRACTICE", "САМОСТОЯТЕЛЬНАЯ ПРАКТИКА")
        }, if (warning) Color(0xFF9A4628) else Mint)
            }
            if(s.hints && !s.demonstration && !warning && lesson.steps.isNotEmpty()) {
                val step=lesson.steps[stage]
                TextButton(onClick={s.direction=0; s.steering=step.steering; s.gear=if(step.distance<0) -1 else 1}, contentPadding=PaddingValues(4.dp),
                    modifier=Modifier.semantics { contentDescription=copy.t("Apply this step's gear and steering", "Выставить передачу и руль для этого шага") }) {
                    Text("${if(step.distance<0) "R" else "D"} · ${(step.steering*lesson.vehicle.maxHandwheelAngle).toInt()}°", fontSize=11.sp)
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(when {
            s.contact -> contactExplanation(s.impact, copy)
            s.boundary -> copy.t("Rewind or restart to return to the practice area.", "Откати назад или начни заново, чтобы вернуться на площадку.")
            s.demonstration && !s.demoPlaying && s.demoIndex >= lesson.route.lastIndex -> copy.t("That's the whole maneuver. Ready to try?", "Вот и весь манёвр. Попробуешь сам?")
            (s.hints || s.demonstration) && lesson.steps.isNotEmpty() -> copy.step(lesson.steps[stage])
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
