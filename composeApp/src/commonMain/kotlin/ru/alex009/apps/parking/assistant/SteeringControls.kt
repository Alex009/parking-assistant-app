package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
@Composable fun SteeringWheel(steering: Float, roadAngle: Float, copy: Copy, size: Dp, handwheel: Float = 540f, enabled: Boolean = true, onSteer: (Float) -> Unit) {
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
        // Separate front-wheel diagram shows the actual tire angle, including full turns of the handwheel.
        val wheelY = c.y - r * .25f
        for (side in listOf(-1f, 1f)) {
            val p = Offset(c.x + side * r * .28f, wheelY)
            rotate(displayed * roadAngle, p) { drawRoundRect(BrightMint, p - Offset(r * .07f, r * .17f), Size(r * .14f, r * .34f), CornerRadius(2f)) }
        }
    }
}
@Composable fun DrivingControls(s: DriveSession, copy: Copy, compact: Boolean = false, onFindPlan: (() -> Unit)? = null) {
    val largeText=LocalDensity.current.fontScale>=1.5f
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clip(Rounded).background(Color.White).padding(horizontal = 10.dp, vertical = 4.dp)) {
        if (s.demonstration) {
            Slider(s.demoIndex, onValueChange = { s.demoPlaying = false; s.seek(it) }, valueRange = 0f..s.lesson.route.lastIndex.toFloat(), modifier = Modifier.semantics { contentDescription = copy.t("Demonstration timeline", "Ход демонстрации") })
            if(largeText) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    SteeringWheel(s.steering,s.lesson.vehicle.maxRoadWheelAngle,copy,92.dp,s.lesson.vehicle.maxHandwheelAngle,enabled=false) { }
                    Column(Modifier.weight(1f)) {
                        Text(steeringPosition(s.steering,copy,s.lesson.vehicle.maxHandwheelAngle),fontSize=11.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold)
                        Text(copy.t("Gear ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}","Передача ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}"),fontSize=11.sp,lineHeight=15.sp)
                    }
                }
                TextButton(onClick={if(s.demoIndex>=s.lesson.route.lastIndex)s.seek(0f);s.demoPlaying=!s.demoPlaying},Modifier.fillMaxWidth()) {
                    Text(copy.t(if(s.demoPlaying) "Pause" else "Play",if(s.demoPlaying) "Пауза" else "Смотреть"),fontSize=12.sp,lineHeight=16.sp)
                }
                Primary(copy.t("Your turn","Попробовать")) {s.reset()}
            } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                SteeringWheel(s.steering,s.lesson.vehicle.maxRoadWheelAngle,copy,92.dp,s.lesson.vehicle.maxHandwheelAngle,enabled=false) { }
                Column(Modifier.weight(1f)) {
                    Text(steeringPosition(s.steering,copy,s.lesson.vehicle.maxHandwheelAngle),fontSize=11.sp,lineHeight=15.sp,color=Ink,fontWeight=FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick={if(s.demoIndex>=s.lesson.route.lastIndex)s.seek(0f);s.demoPlaying=!s.demoPlaying}) {Text(copy.t(if(s.demoPlaying) "Pause" else "Play",if(s.demoPlaying) "Пауза" else "Смотреть"),fontSize=12.sp)}
                        Text(copy.t("Gear ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}","Передача ${if(s.lesson.steps[s.lesson.route[s.demoIndex.toInt()].stage].distance<0) "R" else "D"}"),fontSize=11.sp,color=Muted)
                    }
                    Primary(copy.t("Your turn", "Попробовать")) { s.reset() }
                }
            }
        } else {
            if(!compact) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (s.lesson.steps.isNotEmpty()) s.demo() else onFindPlan?.invoke() }, enabled = s.lesson.steps.isNotEmpty() || onFindPlan != null, contentPadding = PaddingValues(4.dp)) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(17.dp)); Text(copy.t(if (s.lesson.steps.isNotEmpty()) "Show me" else "Layout", if (s.lesson.steps.isNotEmpty()) "Показ" else "К схеме"), fontSize = 11.sp, maxLines = 1)
                }
                TextButton(onClick = { s.hints = !s.hints; if (s.hints) s.usedHints = true }, contentPadding = PaddingValues(4.dp),
                    modifier = Modifier.semantics { stateDescription = copy.t(if (s.hints) "Hints on" else "Hints off", if (s.hints) "Помощь включена" else "Помощь выключена") }) {
                    Text(copy.t(if (s.hints) "Hints ✓" else "Hints", if (s.hints) "Помощь ✓" else "Помощь"), fontSize = 11.sp)
                }
                TextButton(onClick = { s.undo() }, enabled = s.distance > 0f || s.contact || s.boundary, contentPadding = PaddingValues(4.dp)) { Text(copy.t("Rewind", "Откат"), fontSize = 11.sp) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.15f), horizontalAlignment = Alignment.CenterHorizontally) {
                    SteeringWheel(s.steering, s.lesson.vehicle.maxRoadWheelAngle, copy, if (compact) 92.dp else 108.dp, s.lesson.vehicle.maxHandwheelAngle) { s.steering = it }
                    if(!largeText) Text(steeringPosition(s.steering, copy, s.lesson.vehicle.maxHandwheelAngle), fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { s.steering = -1f }, modifier = Modifier.weight(1f).heightIn(min=44.dp), contentPadding = PaddingValues(2.dp)) { Icon(Icons.Default.Refresh,copy.t("Full left lock", "Руль до упора влево"),Modifier.size(20.dp).scale(scaleX=-1f,scaleY=1f)) }
                        TextButton(onClick = { s.steering = 0f }, modifier = Modifier.weight(1f).heightIn(min=44.dp), contentPadding = PaddingValues(2.dp)) { Text("0°", fontSize = 13.sp, lineHeight=16.sp, maxLines=1, modifier = Modifier.semantics { contentDescription = copy.t("Center wheel", "Выпрямить руль") }) }
                        TextButton(onClick = { s.steering = 1f }, modifier = Modifier.weight(1f).heightIn(min=44.dp), contentPadding = PaddingValues(2.dp)) { Icon(Icons.Default.Refresh,copy.t("Full right lock", "Руль до упора вправо"),Modifier.size(20.dp)) }
                    }
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().clip(SmallRounded).background(Paper)) {
                        listOf(-1 to "R", 1 to "D").forEach { (gear, label) ->
                            TextButton(onClick = { s.direction = 0; s.gear = gear }, Modifier.weight(1f).heightIn(min = 44.dp),
                                colors = ButtonDefaults.textButtonColors(backgroundColor = if (s.gear == gear) Ink else Color.Transparent, contentColor = if (s.gear == gear) Color.White else Muted)) {
                                ActionLabel("$label ${copy.t(if (gear < 0) "Back" else "Drive", if (gear < 0) "Назад" else "Вперёд")}", label, fontSize=11.sp)
                            }
                        }
                    }
                    if(!largeText) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pedal(copy.t("STOP", "СТОП"), false, s, Modifier.weight(.85f).height(if (compact) 70.dp else 82.dp))
                        Pedal(copy.t("GO", "ГАЗ"), true, s, Modifier.weight(1f).height(if (compact) 70.dp else 82.dp))
                    }
                    }
                    if(!compact) TextButton(onClick = { s.slow = !s.slow }, contentPadding = PaddingValues(2.dp)) {
                        Text(copy.t(if (s.slow) "Precision pace ✓" else "Precision pace", if (s.slow) "Очень медленно ✓" else "Очень медленно"), fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            if(largeText) {
                Text(steeringPosition(s.steering,copy,s.lesson.vehicle.maxHandwheelAngle),Modifier.fillMaxWidth(),fontSize=11.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Pedal(copy.t("STOP","СТОП"),false,s,Modifier.weight(1f).height(70.dp))
                    Pedal(copy.t("GO","ГАЗ"),true,s,Modifier.weight(1f).height(70.dp))
                }
            }
            Text(if(largeText) copy.t("Hold GO to move", "Удерживай ГАЗ") else copy.t("Hold GO to move · release or STOP to stop", "Держи ГАЗ — едь · отпусти или СТОП — остановись"), Modifier.fillMaxWidth().padding(bottom = 5.dp), fontSize = 10.sp, lineHeight = 13.sp, color = Muted, textAlign = TextAlign.Center)
        }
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
