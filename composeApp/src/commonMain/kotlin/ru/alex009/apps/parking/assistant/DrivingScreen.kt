package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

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
                    IconButton(onClick={options=true}, modifier=Modifier.testTag("driving-options")) {Icon(Icons.Default.MoreVert,copy.t(T.driving_options_and_hints),tint=Color.White)}
                }
                DropdownMenu(expanded=options,onDismissRequest={options=false}) {
                    Text(copy.title(lesson), Modifier.widthIn(max = 260.dp).padding(16.dp), fontWeight = FontWeight.Bold)
                    DropdownMenuItem(onClick={options=false;onBack()}, modifier=Modifier.testTag("driving-back")) {Text(copy.t(if (lesson.custom) T.back_to_editor else T.back_to_lessons))}
                    Divider()
                    DropdownMenuItem(onClick={options=false;openHints()}) {Text(copy.t(T.step_hints))}
                    DropdownMenuItem(onClick={options=false;if(lesson.steps.isNotEmpty())session.demo()else onEdit?.invoke()}, modifier=Modifier.testTag("show-demonstration")) {Text(copy.t(if (lesson.steps.isNotEmpty()) T.show_maneuver else T.edit_layout))}
                    DropdownMenuItem(onClick={options=false;session.hints=!session.hints;telemetry.action(if(session.hints) "guidance_on" else "guidance_off")}) {Text(copy.t(if (session.hints) T.turn_hints_off else T.turn_hints_on))}
                    DropdownMenuItem(onClick={options=false;session.undo()},enabled=session.distance>0||session.contact||session.boundary) {Text(copy.t(T.rewind))}
                    DropdownMenuItem(onClick={options=false;session.slow=!session.slow;telemetry.action(if(session.slow) "precision_on" else "precision_off")}) {Text(copy.t(if (session.slow) T.normal_pace else T.precision_pace))}
                    DropdownMenuItem(onClick={options=false;session.reset()}) {Text(copy.t(T.restart_attempt))}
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
                Text(copy.t(T.guidance_on_the_scene), Modifier.weight(1f))
                Switch(checked = session.hints, onCheckedChange = { session.hints = it; telemetry.action(if(it) "guidance_on" else "guidance_off") },
                    modifier = Modifier.semantics { contentDescription = copy.t(T.guidance_on_the_scene) })
            }
            Text(copy.t(T.shows_the_route_and_turning_space_stops_at_each), fontSize = 12.sp, color = Muted)
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t(T.controls))
            Spacer(Modifier.height(6.dp))
            Text(copy.t(T.drag_the_steering_wheel_by_its_rim_select_r), fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t(T.stars_2))
            Spacer(Modifier.height(6.dp))
            Text(copy.starRules(), fontSize = 13.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            Text(copy.starHelp(), fontSize = 12.sp, lineHeight = 18.sp, color = Muted)
        } },
        confirmButton = { TextButton(onClick = { showHints = false }) { Text(copy.t(T.back_to_driving)) } })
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
        Primary(copy.t(if (lesson.custom) T.back_to_editor else if (campaignIndex(lesson.id) != null && campaignIndex(lesson.id)!! % 10 == 9) T.to_the_checkpoint else if (campaignIndex(lesson.id) != null) T.next_stop else if (lesson.number in 1..5) T.next_lesson_2 else T.back_to_lessons), modifier = modifier, compactText = copy.t(T.action_continue), onClick = onNext)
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
        }, enabled = !sharing, modifier = modifier.testTag("result-share").semantics { contentDescription = copy.t(T.share_result) }) {
            if (sharing) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
            ActionLabel(copy.t(if (sharing) T.preparing_image else T.share_result), copy.t(if (sharing) T.preparing else T.share), fontSize = 14.sp)
        }
    }
    Dialog(onDismissRequest = { }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp + bottomInset), contentAlignment = Alignment.Center) {
            Surface(modifier = Modifier.widthIn(max = 560.dp), shape = Rounded, color = MaterialTheme.colors.surface) {
                BoxWithConstraints {
                    val wide = maxWidth >= 480.dp
                    Column(Modifier.padding(horizontal = 24.dp, vertical = if (wide) 16.dp else 24.dp)) {
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            Text(copy.t(T.you_parked_it), Modifier.testTag("result-heading"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.testTag("result-stars").semantics { contentDescription = copy.t(T.of_3_stars_2, session.stars) }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(3) { Icon(Icons.Default.Star, null, Modifier.size(32.dp), tint = if (it < session.stars) Mint else Muted.copy(alpha = .35f)) }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(copy.t(T.of_3_stars, session.stars), Modifier.testTag("result-score"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Mint)
                            Spacer(Modifier.height(8.dp))
                            Text(copy.starReason(session.hits), fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(16.dp))
                            Text(copy.starRules(), fontSize = 13.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(copy.starHelp(), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            if (shareError) {
                                Spacer(Modifier.height(12.dp))
                                Text(copy.t(T.could_not_share_the_result_please_try_again),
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
                            TextButton(onClick = onBack, modifier = Modifier.weight(1f).testTag("result-back")) { ActionLabel(copy.t(if (lesson.custom) T.editor else T.home_2), copy.t(if (lesson.custom) T.back else T.home), fontSize = 14.sp) }
                            TextButton(onClick = { Analytics.feature("result", "retry"); session.reset() }, modifier = Modifier.weight(1f)) {
                                ActionLabel(copy.t(T.try_again), copy.t(T.retry), fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun MapPanel(lesson: Lesson, s: DriveSession, copy: Copy, modifier: Modifier,
    onHints: () -> Unit, menu: @Composable BoxScope.() -> Unit) {
    var camera by remember(lesson.id) { mutableStateOf(MapCamera.fit(lesson)) }
    var pixels by remember { mutableStateOf(IntSize(1, 1)) }
    var turningPointVisible by remember { mutableStateOf(false) }
    val releaseToFinish by remember(s) { derivedStateOf {
        s.lesson.goal.contains(s.pose) && !s.demonstration && s.distance > .5f
    } }
    LaunchedEffect(s.checkpoint) {
        turningPointVisible = s.checkpoint
        if (s.checkpoint) { delay(4000); turningPointVisible = false }
    }
    Box(modifier.clipToBounds().onSizeChanged { pixels = it }) {
        DrivingMap(lesson, s, s.hints || s.demonstration,
            camera = { camera }, modifier = Modifier.fillMaxSize().pointerInput(lesson.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val t = mapTransform(lesson, pixels.width.toFloat(), pixels.height.toFloat(), camera)
                    s.analytics?.firstAction("map_gesture")
                    camera = camera.copy(x = camera.x - pan.x / t.scale, y = camera.y - pan.y / t.scale, zoom = (camera.zoom * zoom).coerceIn(.4f, 4f))
                }
            }, description = copy.t(T.parking_map_your_car_is_mint_green_park_fully))
        Surface(Modifier.align(Alignment.TopStart).padding(8.dp), color = Ink.copy(alpha = .94f), shape = CircleShape) {
            IconButton(onClick = onHints) {
                Icon(Icons.Default.Info, copy.t(T.step_hints), tint = if (s.checkpoint) BrightMint else Color.White)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MapButton("+", copy.t(T.zoom_in)) { s.analytics?.action("map_zoom"); camera = camera.copy(zoom = (camera.zoom * 1.3f).coerceAtMost(4f)) }
            MapButton("⊙", copy.t(T.fit_layout)) { s.analytics?.action("map_fit"); camera = MapCamera.fit(lesson) }
        }
        Text(copy.t(T.label_1_m_top_view), color = Color(0xFFBCD0DB), fontSize = 9.sp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 18.dp))
        if (s.contact || s.boundary) Surface(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).widthIn(max = 400.dp), color = Color(0xFFFFE9DF), shape = SmallRounded) {
            Column(Modifier.padding(12.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                Text(if (s.contact) contactExplanation(s.impact, copy) else copy.t(T.you_reached_the_edge_of_the_practice_area), fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                TextButton(onClick = { s.undo() }) { Text(copy.t(T.rewind)) }
            }
        } else if (turningPointVisible) TextButton(onClick = onHints,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).widthIn(max = 360.dp),
            shape = SmallRounded, colors = ButtonDefaults.textButtonColors(backgroundColor = Ink, contentColor = BrightMint)) {
            Text(copy.t(T.turning_point_step_hint), fontSize = 12.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else if (releaseToFinish) Text(copy.t(T.release_to_finish), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 64.dp, bottom = 42.dp).clip(SmallRounded).background(BrightMint).padding(10.dp))
        menu()
    }
}
@Composable private fun HintPanel(lesson: Lesson, s: DriveSession, copy: Copy) {
    val stage = if (s.demonstration) lesson.route[s.demoIndex.toInt()].stage else if (s.hints) s.guidedStage else lesson.nearestStage(s.pose)
    val warning = s.contact || s.boundary
    Column(Modifier.fillMaxWidth()) {
        Eyebrow(when {
            s.contact -> copy.t(T.contact_let_s_fix_it)
            s.boundary -> copy.t(T.edge_of_the_practice_area)
            s.demonstration -> copy.t(T.watch_the_wheel_and_front_corners)
            s.checkpoint -> copy.t(T.turning_point_pause_and_adjust)
            lesson.steps.isNotEmpty() -> copy.t(T.step, stage + 1, lesson.steps.size)
            else -> copy.t(T.independent_practice)
        }, if (warning) Color(0xFF9A4628) else Mint)
        Spacer(Modifier.height(5.dp))
        Text(when {
            s.contact -> contactExplanation(s.impact, copy)
            s.boundary -> copy.t(T.rewind_or_restart_to_return_to_the_practice_area)
            s.demonstration && !s.demoPlaying && s.demoIndex >= lesson.route.lastIndex -> copy.t(T.that_s_the_whole_maneuver_ready_to_try)
            lesson.steps.isNotEmpty() -> copy.step(lesson.steps[stage])
            else -> copy.t(T.park_fully_in_the_green_space_straighten_up_and)
        }, color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
        if (lesson.steps.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Eyebrow(copy.t(T.all_steps))
            lesson.steps.forEachIndexed { index, step ->
                Text("${copy.n(index + 1)}. ${copy.step(step)}", Modifier.fillMaxWidth().padding(top = 10.dp),
                    color = if (index == stage) Mint else Ink, fontWeight = if (index == stage) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}
private fun contactExplanation(impact: ContactInfo?, copy: Copy): String {
    val corner = when (impact?.corner) {
        0 -> copy.t(T.front_left)
        1 -> copy.t(T.front_right)
        2 -> copy.t(T.rear_right)
        3 -> copy.t(T.rear_left)
        else -> copy.t(T.car)
    }
    return if (impact?.car == true) copy.t(T.label_1_touched_another_car_rewind_and_leave_more_turning, corner)
        else copy.t(T.label_1_touched_an_obstacle_rewind_and_leave_more_turning, corner)
}
