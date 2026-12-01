package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*

fun wheelDragDelta(previous: Point, next: Point, cx: Float, cy: Float): Float {
    if (hypot(previous.x - cx, previous.y - cy) < 12 || hypot(next.x - cx, next.y - cy) < 12) return 0f
    return angleDifference(atan2(next.y - cy, next.x - cx), atan2(previous.y - cy, previous.x - cx)) * 180f / PI.toFloat()
}
@Composable fun SteeringWheel(steering: Float, copy: Copy, size: Dp, handwheel: Float = 540f, enabled: Boolean = true, onSteer: (Float) -> Unit) {
    val animated by animateFloatAsState(steering, animationSpec=tween(if(enabled) 0 else 350))
    val displayed = if(enabled) steering else animated
    val current by rememberUpdatedState(steering); val change by rememberUpdatedState(onSteer)
    Canvas(Modifier.size(size).semantics {
        contentDescription = if(!enabled) copy.t("Demonstrated steering wheel", "Руль в демонстрации") else copy.t("Steering wheel. Drag around the rim. Center is zero.", "Руль. Вращай за обод. Прямо — ноль градусов.")
        stateDescription = "${(steering * handwheel).roundToInt()}°"
        if(enabled) {
        progressBarRangeInfo = ProgressBarRangeInfo(steering, -1f..1f)
        setProgress { change(it.coerceIn(-1f, 1f)); true }
        customActions = listOf(CustomAccessibilityAction(copy.t("Turn left", "Повернуть влево")) { change((current - 1f / 6).coerceAtLeast(-1f)); true },
            CustomAccessibilityAction(copy.t("Turn right", "Повернуть вправо")) { change((current + 1f / 6).coerceAtMost(1f)); true },
            CustomAccessibilityAction(copy.t("Center wheel", "Выпрямить руль")) { change(0f); true })
        }
    }.pointerInput(enabled) {
        if(!enabled) return@pointerInput
        var previous = Point(0f, 0f)
        detectDragGestures(onDragStart = { previous = Point(it.x, it.y) }) { event, _ ->
            event.consume(); val next = Point(event.position.x, event.position.y)
            val delta = wheelDragDelta(previous, next, this.size.width / 2f, this.size.height / 2f)
            change((current + delta / handwheel).coerceIn(-1f, 1f)); previous = next
        }
    }) {
        val c = center; val r = min(this.size.width, this.size.height) * .41f
        drawCircle(Paper, r * 1.17f, c)
        // Fixed marker + rotating yellow stripe make zero position unambiguous.
        drawLine(Mint, Offset(c.x, c.y - r * 1.15f), Offset(c.x, c.y - r * 1.02f), 3.dp.toPx(), StrokeCap.Round)
        rotate(displayed * handwheel, c) {
            drawCircle(Ink, r, c, style = Stroke(width = r * .16f))
            for (angle in listOf(0f, 120f, 240f)) rotate(angle, c) {
                drawLine(Ink, c, Offset(c.x, c.y + r * .92f), r * .13f, StrokeCap.Round)
            }
            drawCircle(Ink, r * .29f, c)
            drawLine(Gold, Offset(c.x, c.y - r * 1.05f), Offset(c.x, c.y - r * .91f), r * .17f, StrokeCap.Round)
        }
    }
}
@Composable fun DrivingControls(s: DriveSession, copy: Copy, compact: Boolean = false) {
    val largeText=LocalDensity.current.fontScale>=1.5f
    Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (s.demonstration) {
            Slider(s.demoIndex, onValueChange = { s.demoPlaying = false; s.seek(it) }, onValueChangeFinished = { s.analytics?.action("demo_seek") }, valueRange = 0f..s.lesson.route.lastIndex.toFloat(), modifier = Modifier.semantics { contentDescription = copy.t("Demonstration timeline", "Ход демонстрации") })
            if(largeText) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    SteeringWheel(s.steering,copy,120.dp,s.lesson.vehicle.maxHandwheelAngle,enabled=false) { }
                    Column(Modifier.weight(1f)) {
                        Text(steeringPosition(s.steering,copy,s.lesson.vehicle.maxHandwheelAngle),fontSize=11.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold)
                        Text(copy.t("Gear ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}","Передача ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}"),fontSize=11.sp,lineHeight=15.sp)
                    }
                }
                TextButton(onClick={if(s.demoIndex>=s.lesson.route.lastIndex)s.seek(0f);s.demoPlaying=!s.demoPlaying;s.analytics?.action(if(s.demoPlaying) "demo_play" else "demo_pause")},Modifier.fillMaxWidth()) {
                    Text(copy.t(if(s.demoPlaying) "Pause" else "Play",if(s.demoPlaying) "Пауза" else "Смотреть"),fontSize=12.sp,lineHeight=16.sp)
                }
                Primary(copy.t("Your turn","Попробовать"), compactText = copy.t("Drive", "Ехать")) {s.reset()}
            } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                SteeringWheel(s.steering,copy,120.dp,s.lesson.vehicle.maxHandwheelAngle,enabled=false) { }
                Column(Modifier.weight(1f)) {
                    Text(steeringPosition(s.steering,copy,s.lesson.vehicle.maxHandwheelAngle),fontSize=11.sp,lineHeight=15.sp,color=Ink,fontWeight=FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick={if(s.demoIndex>=s.lesson.route.lastIndex)s.seek(0f);s.demoPlaying=!s.demoPlaying;s.analytics?.action(if(s.demoPlaying) "demo_play" else "demo_pause")}) {Text(copy.t(if(s.demoPlaying) "Pause" else "Play",if(s.demoPlaying) "Пауза" else "Смотреть"),fontSize=12.sp)}
                        Text(copy.t("Gear ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}","Передача ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}"),fontSize=11.sp,color=Muted)
                    }
                    Primary(copy.t("Your turn", "Попробовать"), compactText = copy.t("Drive", "Ехать")) { s.reset() }
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wheelSize = minOf((maxWidth - 12.dp) * .52f, if (compact) 168.dp else 196.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(wheelSize), horizontalAlignment = Alignment.CenterHorizontally) {
                        SteeringWheel(s.steering, copy, wheelSize, s.lesson.vehicle.maxHandwheelAngle) { s.analytics?.firstAction("steer"); s.steering = it }
                        Text("${if (s.steering < -.003f) "← " else if (s.steering > .003f) "→ " else ""}${abs(s.steering * s.lesson.vehicle.maxHandwheelAngle).roundToInt()}°",
                            fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Paper)) {
                            listOf(-1 to "R", 1 to "D").forEach { (gear, label) ->
                                TextButton(onClick = { s.direction = 0; s.gear = gear }, Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                        contentDescription = copy.t(if (gear < 0) "R · Reverse" else "D · Drive", if (gear < 0) "R · Назад" else "D · Вперёд")
                                        selected = s.gear == gear
                                    }, contentPadding = PaddingValues(4.dp),
                                    colors = ButtonDefaults.textButtonColors(backgroundColor = if (s.gear == gear) Ink else Color.Transparent, contentColor = if (s.gear == gear) Color.White else Muted)) {
                                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (!largeText) {
                            Spacer(Modifier.height(10.dp))
                            Pedals(s, copy, if (compact) 78.dp else 90.dp)
                        }
                    }
                }
            }
            if (largeText) {
                Spacer(Modifier.height(8.dp))
                Pedals(s, copy, 78.dp)
            }
        }
    }
}
@Composable private fun Pedals(s: DriveSession, copy: Copy, height: Dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pedal(copy.t("STOP", "СТОП"), false, s, Modifier.weight(1f).height(height))
        Pedal(copy.t("GO", "ГАЗ"), true, s, Modifier.weight(1f).height(height))
    }
}
fun steeringPosition(s: Float, copy: Copy, handwheel: Float = 540f): String {
    val degrees = abs(s * handwheel).roundToInt()
    return if (degrees < 2) copy.t("0° · wheels straight", "0° · колёса прямо")
        else copy.t("${if (s < 0) "←" else "→"} $degrees° · ${if (degrees >= 360) "${degrees / 360} turn + ${degrees % 360}°" else "wheel"}",
            "${if (s < 0) "←" else "→"} $degrees° · ${if (degrees >= 360) "${degrees / 360} об. + ${degrees % 360}°" else "руль"}")
}
@Composable private fun Pedal(label: String, accelerator: Boolean, s: DriveSession, modifier: Modifier) {
    val interactions = remember { MutableInteractionSource() }; val pressed by interactions.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (accelerator) { if (pressed) { s.checkpoint = false; s.direction = s.gear } else s.direction = 0 }
        else { s.braking = pressed; if (pressed) s.direction = 0 }
    }
    DisposableEffect(Unit) { onDispose { s.direction = 0; s.braking = false } }
    Button(onClick = { if (!accelerator) s.direction = 0 }, interactionSource = interactions,
        enabled = !accelerator || (!s.contact && !s.boundary && !s.complete),
        modifier = modifier.semantics {
            contentDescription = label
            if (accelerator) customActions = listOf(CustomAccessibilityAction(label) { s.nudge(s.gear); true })
        }, colors = ButtonDefaults.buttonColors(backgroundColor = if (accelerator) Mint else Ink, contentColor = Color.White),
        shape = RoundedCornerShape(if (accelerator) 14.dp else 10.dp), contentPadding = PaddingValues(4.dp), elevation = ButtonDefaults.elevation(0.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(26.dp, 15.dp)) { repeat(3) { i -> drawLine(Color.White.copy(alpha = .55f), Offset(0f, i * 5.dp.toPx()), Offset(size.width, i * 5.dp.toPx()), 1.dp.toPx()) } }
            Spacer(Modifier.height(5.dp)); Text(label, fontSize = 12.sp, lineHeight=15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
