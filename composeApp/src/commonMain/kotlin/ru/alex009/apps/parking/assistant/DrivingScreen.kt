package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*

@Composable fun DrivingScreen(lesson: Lesson, copy: Copy, hintsInitially: Boolean, onBack: () -> Unit,
    onComplete: (Int) -> Unit, onNext: () -> Unit, onEdit: (() -> Unit)? = null, entryPoint: String = "unknown") {
    val session = remember { DriveSession(lesson, hintsInitially) }; val latestFinish by rememberUpdatedState(onComplete)
    val telemetry = remember(session) { DrivingAnalytics(session, entryPoint) }
    DisposableEffect(session) {
        session.analytics = telemetry; telemetry.start()
        onDispose { telemetry.dispose(); session.analytics = null }
    }
    var options by remember { mutableStateOf(false) }
    var showHints by remember { mutableStateOf(false) }
    fun openHints() {
        telemetry.action("hints_open")
        showHints = true
    }
    LaunchedEffect(options, showHints, ParkingLinkInbox.pending) {
        if (options || showHints || ParkingLinkInbox.pending != null) { session.direction = 0; session.demoPlaying = false }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, session) {
        telemetry.foreground(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) telemetry.foreground(true)
            if (event == Lifecycle.Event.ON_PAUSE) { telemetry.foreground(false); session.direction = 0; session.demoPlaying = false }
        }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer); session.direction = 0 }
    }
    LaunchedEffect(session) {
        var previous = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }; val dt = ((now - previous) / 1_000_000_000f).coerceIn(0f, .045f); previous = now
            session.tick(dt, latestFinish)
        }
    }
    if (options) AnalyticsScreen("driving_options")
    if (showHints) AnalyticsScreen("step_hints")
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val landscape = maxWidth > maxHeight && maxWidth > 520.dp
    val compactControls = maxWidth <= 360.dp || landscape
    val scene: @Composable (Modifier) -> Unit = { modifier ->
        MapPanel(lesson, session, copy, modifier, onHints = ::openHints) {
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Surface(color = Ink.copy(alpha = .94f), shape = CircleShape) {
                    IconButton(onClick={options=true}) {Icon(Icons.Default.MoreVert,copy.t("Driving options and hints","Управление и подсказки"),tint=Color.White)}
                }
                DropdownMenu(expanded=options,onDismissRequest={options=false}) {
                    Text(copy.title(lesson), Modifier.widthIn(max = 260.dp).padding(16.dp), fontWeight = FontWeight.Bold)
                    DropdownMenuItem(onClick={options=false;onBack()}) {Text(copy.t(if(lesson.custom) "Back to editor" else "Back to lessons", if(lesson.custom) "К редактору" else "К урокам"))}
                    Divider()
                    DropdownMenuItem(onClick={options=false;openHints()}) {Text(copy.t("Step hints", "Подсказки шагов"))}
                    DropdownMenuItem(onClick={options=false;if(lesson.steps.isNotEmpty())session.demo()else onEdit?.invoke()}) {Text(copy.t(if(lesson.steps.isNotEmpty())"Show maneuver"else"Edit layout",if(lesson.steps.isNotEmpty())"Показать манёвр"else"Изменить схему"))}
                    DropdownMenuItem(onClick={options=false;session.hints=!session.hints;telemetry.action(if(session.hints) "guidance_on" else "guidance_off")}) {Text(copy.t(if(session.hints)"Turn hints off"else"Turn hints on",if(session.hints)"Выключить помощь"else"Включить помощь"))}
                    DropdownMenuItem(onClick={options=false;session.undo()},enabled=session.distance>0||session.contact||session.boundary) {Text(copy.t("Rewind", "Откатить попытку"))}
                    DropdownMenuItem(onClick={options=false;session.slow=!session.slow;telemetry.action(if(session.slow) "precision_on" else "precision_off")}) {Text(copy.t(if(session.slow)"Normal pace"else"Precision pace",if(session.slow)"Обычная скорость"else"Очень медленная скорость"))}
                    DropdownMenuItem(onClick={options=false;session.reset()}) {Text(copy.t("Restart attempt", "Начать заново"))}
                }
            }
        }
    }
    if (landscape) {
        Row(Modifier.fillMaxSize()) {
            scene(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(280.dp).fillMaxHeight().background(Color.White).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                DrivingControls(session, copy, compact = true)
            }
        }
    } else Column(Modifier.fillMaxSize()) {
        scene(Modifier.weight(1f).fillMaxWidth())
        DrivingControls(session, copy, compact = compactControls)
    }
    }
    if (showHints) AlertDialog(onDismissRequest = { showHints = false }, shape = Rounded,
        title = { Text(copy.title(lesson), fontWeight = FontWeight.Bold) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            HintPanel(lesson, session, copy)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(copy.t("Guidance on the scene", "Помощь на сцене"), Modifier.weight(1f))
                Switch(checked = session.hints, onCheckedChange = { session.hints = it; telemetry.action(if(it) "guidance_on" else "guidance_off") },
                    modifier = Modifier.semantics { contentDescription = copy.t("Guidance on the scene", "Помощь на сцене") })
            }
            Text(copy.t("Shows the route and turning space. Stops at each turning point when you follow the steps.",
                "Показывает маршрут и место для поворота. Останавливает в точках поворота, если ехать по шагам."), fontSize = 12.sp, color = Muted)
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t("CONTROLS", "УПРАВЛЕНИЕ"))
            Spacer(Modifier.height(6.dp))
            Text(copy.t("Drag the steering wheel by its rim. Select R to reverse or D to drive forward. Hold GO to move; release it or press STOP to stop.",
                "Вращай руль за обод. Выбери R для движения назад или D для движения вперёд. Держи ГАЗ, чтобы ехать; отпусти его или нажми СТОП, чтобы остановиться."), fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t("STARS", "ЗВЁЗДЫ"))
            Spacer(Modifier.height(6.dp))
            Text(copy.starRules(), fontSize = 13.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            Text(copy.starHelp(), fontSize = 12.sp, lineHeight = 18.sp, color = Muted)
        } },
        confirmButton = { TextButton(onClick = { showHints = false }) { Text(copy.t("Back to driving", "К движению")) } })
    if (session.complete) ParkingResultDialog(session, copy, onBack, onNext)
}
@Composable internal fun ParkingResultDialog(session: DriveSession, copy: Copy, onBack: () -> Unit, onNext: () -> Unit) {
    AnalyticsScreen("level_result")
    val lesson = session.lesson
    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf(false) }
    // A dialog has its own window; retain the host's bottom inset for edge-to-edge Android.
    val bottomInset = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val nextAction: @Composable (Modifier) -> Unit = { modifier ->
        Primary(copy.t(if (lesson.custom) "Back to editor" else if (campaignIndex(lesson.id) != null && campaignIndex(lesson.id)!! % 10 == 9) "To the checkpoint" else if (campaignIndex(lesson.id) != null) "Next stop" else if (lesson.number in 1..5) "Next lesson" else "Back to lessons", if (lesson.custom) "К редактору" else if (campaignIndex(lesson.id) != null && campaignIndex(lesson.id)!! % 10 == 9) "К чекпоинту" else if (campaignIndex(lesson.id) != null) "Следующая задача" else if (lesson.number in 1..5) "Следующий урок" else "К урокам"), modifier = modifier, compactText = copy.t("Continue", "Дальше"), onClick = onNext)
    }
    val shareAction: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(onClick = {
            if (sharing || !session.complete || session.demonstration) return@TextButton
            val result = session.resultSnapshot()
            Analytics.event("share_requested", "content_type" to "result_image")
            sharing = true; shareError = false
            scope.launch {
                try {
                    withFrameNanos { }
                    shareResultImage(renderParkingResult(result, copy, measurer), result.caption(copy))
                    Analytics.event("share", "content_type" to "result_image", "method" to "system", "status" to "sheet_opened")
                } catch (cancelled: CancellationException) { throw cancelled }
                  catch (_: Exception) { shareError = true; Analytics.event("share_error", "content_type" to "result_image") }
                finally { sharing = false }
            }
        }, enabled = !sharing, modifier = modifier.testTag("result-share").semantics { contentDescription = copy.t("Share result", "Поделиться результатом") }) {
            if (sharing) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
            ActionLabel(copy.t(if (sharing) "Preparing image…" else "Share result", if (sharing) "Готовим картинку…" else "Поделиться результатом"), copy.t(if (sharing) "Preparing…" else "Share", if (sharing) "Готовим…" else "Поделиться"), fontSize = 14.sp)
        }
    }
    Dialog(onDismissRequest = { }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp + bottomInset), contentAlignment = Alignment.Center) {
            Surface(modifier = Modifier.widthIn(max = 560.dp), shape = Rounded, color = MaterialTheme.colors.surface) {
                BoxWithConstraints {
                    val wide = maxWidth >= 480.dp
                    Column(Modifier.padding(horizontal = 24.dp, vertical = if (wide) 16.dp else 24.dp)) {
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            Text(copy.t("You parked it!", "Получилось!"), Modifier.testTag("result-heading"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.testTag("result-stars").semantics { contentDescription = copy.t("${session.stars} of 3 stars", "Звёзд: ${session.stars} из 3") }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(3) { Icon(Icons.Default.Star, null, Modifier.size(32.dp), tint = if (it < session.stars) Mint else Muted.copy(alpha = .35f)) }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(copy.t("${session.stars} of 3 stars", "${session.stars} из 3 звёзд"), Modifier.testTag("result-score"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Mint)
                            Spacer(Modifier.height(8.dp))
                            Text(copy.starReason(session.hits), fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(16.dp))
                            Text(copy.starRules(), fontSize = 13.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(copy.starHelp(), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            if (shareError) {
                                Spacer(Modifier.height(12.dp))
                                Text(copy.t("Could not share the result. Please try again.", "Не удалось поделиться результатом. Попробуй ещё раз."),
                                    color = MaterialTheme.colors.error, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                        }
                        Spacer(Modifier.height(if (wide) 12.dp else 20.dp))
                        if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            nextAction(Modifier.weight(1f)); shareAction(Modifier.weight(1f))
                        } else {
                            nextAction(Modifier.fillMaxWidth()); shareAction(Modifier.fillMaxWidth())
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onBack, modifier = Modifier.weight(1f)) { ActionLabel(copy.t(if(lesson.custom) "Editor" else "Home", if(lesson.custom) "К редактору" else "Главная"), copy.t(if(lesson.custom) "Back" else "Home", if(lesson.custom) "Назад" else "Домой"), fontSize = 14.sp) }
                            TextButton(onClick = { Analytics.feature("result", "retry"); session.reset() }, modifier = Modifier.weight(1f)) {
                                ActionLabel(copy.t("Try again", "Повторить"), copy.t("Retry", "Ещё"), fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun MapPanel(lesson: Lesson, s: DriveSession, copy: Copy, modifier: Modifier,
    onHints: () -> Unit, menu: @Composable BoxScope.() -> Unit) {
    var camera by remember(lesson.id) { mutableStateOf(MapCamera.fit(lesson)) }
    var pixels by remember { mutableStateOf(IntSize(1, 1)) }
    var turningPointVisible by remember { mutableStateOf(false) }
    LaunchedEffect(s.checkpoint) {
        turningPointVisible = s.checkpoint
        if (s.checkpoint) { delay(4000); turningPointVisible = false }
    }
    Box(modifier.clipToBounds().onSizeChanged { pixels = it }) {
        ParkingMap(lesson, s.pose, s.steering, s.hints || s.demonstration, s.trail, s.contact,
            camera = camera, modifier = Modifier.fillMaxSize().pointerInput(lesson.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val t = mapTransform(lesson, pixels.width.toFloat(), pixels.height.toFloat(), camera)
                    s.analytics?.firstAction("map_gesture")
                    camera = camera.copy(x = camera.x - pan.x / t.scale, y = camera.y - pan.y / t.scale, zoom = (camera.zoom * zoom).coerceIn(.4f, 4f))
                }
            }, impact = s.impact?.point, description = copy.t("Parking map. Your car is mint green. Park fully in the outlined green space.", "Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону."))
        Surface(Modifier.align(Alignment.TopStart).padding(8.dp), color = Ink.copy(alpha = .94f), shape = CircleShape) {
            IconButton(onClick = onHints) {
                Icon(Icons.Default.Info, copy.t("Step hints", "Подсказки шагов"), tint = if (s.checkpoint) BrightMint else Color.White)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MapButton("+", copy.t("Zoom in", "Приблизить")) { s.analytics?.action("map_zoom"); camera = camera.copy(zoom = (camera.zoom * 1.3f).coerceAtMost(4f)) }
            MapButton("⊙", copy.t("Fit layout", "Вся схема")) { s.analytics?.action("map_fit"); camera = MapCamera.fit(lesson) }
        }
        Text(copy.t("1 m · top view", "1 м · вид сверху"), color = Color(0xFFBCD0DB), fontSize = 9.sp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 18.dp))
        if (s.contact || s.boundary) Surface(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).widthIn(max = 400.dp), color = Color(0xFFFFE9DF), shape = SmallRounded) {
            Column(Modifier.padding(12.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                Text(if (s.contact) contactExplanation(s.impact, copy) else copy.t("You reached the edge of the practice area.", "Ты достиг края площадки."), fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                TextButton(onClick = { s.undo() }) { Text(copy.t("Rewind", "Откатить попытку")) }
            }
        } else if (turningPointVisible) TextButton(onClick = onHints,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).widthIn(max = 360.dp),
            shape = SmallRounded, colors = ButtonDefaults.textButtonColors(backgroundColor = Ink, contentColor = BrightMint)) {
            Text(copy.t("Turning point · step hint", "Точка поворота · подсказка шага"), fontSize = 12.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else if (lesson.goal.contains(s.pose) && !s.demonstration && s.distance > .5f) Text(copy.t("Release to finish ✓", "Отпусти кнопку для завершения ✓"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).clip(SmallRounded).background(BrightMint).padding(10.dp))
        menu()
    }
}
@Composable private fun HintPanel(lesson: Lesson, s: DriveSession, copy: Copy) {
    val stage = if (s.demonstration) lesson.route[s.demoIndex.toInt()].stage else if (s.hints) s.guidedStage else lesson.nearestStage(s.pose)
    val warning = s.contact || s.boundary
    Column(Modifier.fillMaxWidth()) {
        Eyebrow(when {
            s.contact -> copy.t("CONTACT · LET'S FIX IT", "КАСАНИЕ · ДАВАЙ ИСПРАВИМ")
            s.boundary -> copy.t("EDGE OF THE PRACTICE AREA", "КРАЙ ПЛОЩАДКИ")
            s.demonstration -> copy.t("WATCH THE WHEEL AND FRONT CORNERS", "СЛЕДИ ЗА РУЛЁМ И УГЛАМИ МАШИНЫ")
            s.checkpoint -> copy.t("TURNING POINT · PAUSE AND ADJUST", "ТОЧКА ПОВОРОТА · СМЕНИ ПОЛОЖЕНИЕ РУЛЯ")
            lesson.steps.isNotEmpty() -> copy.t("STEP ${stage + 1} / ${lesson.steps.size}", "ШАГ ${stage + 1} / ${lesson.steps.size}")
            else -> copy.t("INDEPENDENT PRACTICE", "САМОСТОЯТЕЛЬНАЯ ПРАКТИКА")
        }, if (warning) Color(0xFF9A4628) else Mint)
        Spacer(Modifier.height(5.dp))
        Text(when {
            s.contact -> contactExplanation(s.impact, copy)
            s.boundary -> copy.t("Rewind or restart to return to the practice area.", "Откати назад или начни заново, чтобы вернуться на площадку.")
            s.demonstration && !s.demoPlaying && s.demoIndex >= lesson.route.lastIndex -> copy.t("That's the whole maneuver. Ready to try?", "Вот и весь манёвр. Попробуешь сам?")
            lesson.steps.isNotEmpty() -> copy.step(lesson.steps[stage])
            else -> copy.t("Park fully in the green space, straighten up and release the drive button.", "Встань целиком в зелёную зону, выровняйся и отпусти кнопку движения.")
        }, color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
        if (lesson.steps.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t("ALL STEPS", "ВСЕ ШАГИ"))
            lesson.steps.forEachIndexed { index, step ->
                Text("${index + 1}. ${copy.step(step)}", Modifier.fillMaxWidth().padding(top = 10.dp),
                    color = if (index == stage) Mint else Ink, fontWeight = if (index == stage) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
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
