package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.*

val Ink = Color(0xFF172F40)
val Muted = Color(0xFF617584)
val Mint = Color(0xFF087F6D)
val BrightMint = Color(0xFF5CE0BB)
val Paper = Color(0xFFF3F6F8)
val MapBackground = Color(0xFF142E3E)
val Gold = Color(0xFFFFCE7A)

@Composable
fun ParkingMap(lesson: Lesson, pose: Pose, steering: Float, hints: Boolean,
    trail: List<Pose> = emptyList(), contact: Boolean = false, miniature: Boolean = false,
    modifier: Modifier = Modifier, description: String = "", impact: Point? = null, camera: MapCamera? = null, selected: Int? = null,
    cameraProvider: (() -> MapCamera)? = null) {
    val cameraPosition = cameraProvider ?: { camera ?: MapCamera.fit(lesson) }
    val zoom by remember(lesson, cameraProvider, camera) { derivedStateOf { cameraPosition().zoom } }
    val drawingCamera = remember(lesson, zoom) { MapCamera.fit(lesson).copy(zoom = zoom) }
    Box(modifier.testTag("parking-scene").semantics { contentDescription = description }.clipToBounds()) {
        Canvas(Modifier.matchParentSize()) { drawParkingGrid(lesson, miniature, cameraPosition()) }
        // Pan the retained vector commands, rather than rebuilding every car's
        // geometry for every pointer sample. Zoom re-records at full vector quality.
        Canvas(Modifier.matchParentSize().graphicsLayer {
            val base = mapTransform(lesson, size.width, size.height, drawingCamera, if (miniature) 10f else 18f)
            val target = mapTransform(lesson, size.width, size.height, cameraPosition(), if (miniature) 10f else 18f)
            translationX = target.ox - base.ox
            translationY = target.oy - base.oy
        }) {
            drawParkingObjects(lesson, hints, miniature, drawingCamera, selected)
            drawParkingForeground(lesson, pose, steering, hints, trail, contact, miniature, impact, drawingCamera, selected, null)
        }
        if (!miniature) Canvas(Modifier.matchParentSize()) {
            drawMapScale(mapTransform(lesson, size.width, size.height, cameraPosition()))
        }
    }
}

/** State that changes every frame is read in drawing, never by the screen's composition. */
@Composable internal fun DrivingMap(lesson: Lesson, session: DriveSession, hints: Boolean,
    camera: () -> MapCamera, modifier: Modifier, description: String) {
    Box(modifier.testTag("parking-scene").semantics { contentDescription = description }) {
        Canvas(Modifier.matchParentSize().cachedDrawingLayer()) {
            drawParkingBackground(lesson, hints, false, camera(), null)
        }
        Canvas(Modifier.matchParentSize().drawWithCache {
            val steering = session.steering
            // Paths live in car-local coordinates. Moving the car only transforms them;
            // only a steering change needs to integrate the bicycle model again.
            val predictions = if (hints) predictedTracks(steering, lesson.vehicle) else null
            onDrawBehind {
                drawParkingForeground(lesson, session.pose, steering, hints, session.trail,
                    session.contact, false, session.impact?.point, camera(), null, null, predictions)
                drawMapScale(mapTransform(lesson, size.width, size.height, camera()))
            }
        }) {}
    }
}

private data class PredictedTracks(val edges: List<Path>)
private fun predictedTracks(steering: Float, vehicle: Vehicle): PredictedTracks {
    val edges = mutableListOf<Path>()
    for (direction in listOf(-1f, 1f)) {
        var predicted = Pose(0f, 0f)
        val left = Path(); val right = Path()
        repeat(65) { index ->
            val l = predicted.local(-vehicle.width / 2, vehicle.front)
            val r = predicted.local(vehicle.width / 2, vehicle.front)
            if (index == 0) { left.moveTo(l.x, l.y); right.moveTo(r.x, r.y) }
            else { left.lineTo(l.x, l.y); right.lineTo(r.x, r.y) }
            predicted = advance(predicted, direction * .05f, steering, vehicle)
        }
        edges += left; edges += right
    }
    return PredictedTracks(edges)
}
private fun DrawScope.drawPredictedTracks(tracks: PredictedTracks, pose: Pose, transform: MapTransform) {
    withTransform({
        translate(transform.ox + pose.x * transform.scale, transform.oy + pose.y * transform.scale)
        rotate(pose.heading * 180f / PI.toFloat(), Offset.Zero)
        scale(transform.scale, transform.scale, Offset.Zero)
    }) {
        tracks.edges.forEach { drawPath(it, Gold.copy(alpha = .5f), style = Stroke(1.4f / transform.scale)) }
    }
}

/** Shared by the interactive scene and result-image export. */
internal fun DrawScope.drawParkingMap(lesson: Lesson, pose: Pose, steering: Float, hints: Boolean,
    trail: List<Pose> = emptyList(), contact: Boolean = false, miniature: Boolean = false,
    impact: Point? = null, camera: MapCamera? = null, selected: Int? = null, startOutline: Pose? = null) {
    drawParkingBackground(lesson, hints, miniature, camera, selected)
    drawParkingForeground(lesson, pose, steering, hints, trail, contact, miniature, impact, camera, selected, startOutline)
    if (!miniature) drawMapScale(mapTransform(lesson, size.width, size.height, camera))
}

private fun DrawScope.drawParkingBackground(lesson: Lesson, hints: Boolean, miniature: Boolean, camera: MapCamera?, selected: Int?) {
    drawParkingGrid(lesson, miniature, camera)
    drawParkingObjects(lesson, hints, miniature, camera, selected)
}

private fun DrawScope.drawParkingGrid(lesson: Lesson, miniature: Boolean, camera: MapCamera?) {
    drawRect(MapBackground)
    val transform = mapTransform(lesson, size.width, size.height, camera, if (miniature) 10f else 18f)
    fun screen(p: Point) = transform.screen(p).let { Offset(it.x, it.y) }
    for (x in floor(transform.world(0f, 0f).x).toInt().coerceAtLeast(-150)..ceil(transform.world(size.width, size.height).x).toInt().coerceAtMost(150))
        drawLine(Color(0xFF234253), Offset(screen(Point(x.toFloat(), 0f)).x, 0f), Offset(screen(Point(x.toFloat(), 0f)).x, size.height), .6f)
    for (y in floor(transform.world(0f, 0f).y).toInt().coerceAtLeast(-150)..ceil(transform.world(size.width, size.height).y).toInt().coerceAtMost(150))
        drawLine(Color(0xFF234253), Offset(0f, screen(Point(0f, y.toFloat())).y), Offset(size.width, screen(Point(0f, y.toFloat())).y), .6f)
}

private fun DrawScope.drawParkingObjects(lesson: Lesson, hints: Boolean, miniature: Boolean, camera: MapCamera?, selected: Int?) {
    val transform = mapTransform(lesson, size.width, size.height, camera, if (miniature) 10f else 18f)
    val scale = transform.scale; val ox = transform.ox; val oy = transform.oy
    fun screen(p: Point) = transform.screen(p).let { Offset(it.x, it.y) }
    fun polygon(points: List<Point>) = Path().apply {
        points.forEachIndexed { i, p -> val v = screen(p); if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y) }; close()
    }
    val g = lesson.goal; val c = g.center; val gp = Pose(c.x, c.y, g.pose.heading)
    val target = listOf(gp.local(-g.width / 2, g.length / 2), gp.local(g.width / 2, g.length / 2),
        gp.local(g.width / 2, -g.length / 2), gp.local(-g.width / 2, -g.length / 2))
    drawPath(polygon(target), BrightMint.copy(alpha = .13f))
    drawPath(polygon(target), if (selected == -2) Gold else BrightMint, style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
    val tc = screen(c)
    drawCircle(BrightMint.copy(alpha = .17f), scale * .45f, tc)
    drawLine(BrightMint, tc + Offset(-scale * .18f, 0f), tc + Offset(-scale * .03f, scale * .15f), 2f, StrokeCap.Round)
    drawLine(BrightMint, tc + Offset(-scale * .03f, scale * .15f), tc + Offset(scale * .24f, -scale * .17f), 2f, StrokeCap.Round)
    lesson.barriers.forEachIndexed { index, b ->
        if (b.car) {
            val v = Vehicle(b.width, b.height, b.height * .6f, b.height * .18f)
            val center = Pose(b.x + b.width / 2, b.y + b.height / 2, b.angle)
            val rear = center.local(0f, -(v.front - v.rearOverhang) / 2)
            drawVehicle(Pose(rear.x, rear.y, b.angle), 0f, Color(0xFF6F8797), false, scale, ox, oy, v)
        } else drawPath(polygon(b.polygon), Color(0xFF9DAFBA))
        if (selected == index) drawPath(polygon(b.polygon), Gold, style = Stroke(3f))
    }
    if (hints) {
        val reference = Path()
        lesson.route.forEachIndexed { i, p -> val v = screen(Point(p.pose.x, p.pose.y))
            if (i == 0) reference.moveTo(v.x, v.y) else reference.lineTo(v.x, v.y) }
        drawPath(reference, BrightMint.copy(alpha = .40f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f))))
    }
}

private fun DrawScope.drawParkingForeground(lesson: Lesson, pose: Pose, steering: Float, hints: Boolean,
    trail: List<Pose>, contact: Boolean, miniature: Boolean, impact: Point?, camera: MapCamera?,
    selected: Int?, startOutline: Pose?, predictions: PredictedTracks? = null) {
    val transform = mapTransform(lesson, size.width, size.height, camera, if (miniature) 10f else 18f)
    val scale = transform.scale; val ox = transform.ox; val oy = transform.oy
    fun screen(p: Point) = transform.screen(p).let { Offset(it.x, it.y) }
    fun polygon(points: List<Point>) = Path().apply {
        points.forEachIndexed { i, p -> val v = screen(p); if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y) }; close()
    }
    if (hints) drawPredictedTracks(predictions ?: predictedTracks(steering, lesson.vehicle), pose, transform)
    startOutline?.let {
        drawPath(polygon(footprint(it, lesson.vehicle)), Color.White.copy(alpha = .7f),
            style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f))))
    }
    if (trail.size > 1) {
        val path = Path()
        trail.forEachIndexed { i, p -> val v = screen(Point(p.x, p.y))
            if (i == 0) path.moveTo(v.x, v.y) else path.lineTo(v.x, v.y) }
        drawPath(path, if (startOutline != null) Gold else Color.White.copy(alpha = .35f),
            style = Stroke(if (startOutline != null) 4.5f else 2.5f, cap = StrokeCap.Round))
    }
    drawVehicle(pose, steering, if (contact) Color(0xFFFF9C84) else BrightMint, true, scale, ox, oy, lesson.vehicle)
    if (selected == -1) drawPath(polygon(footprint(pose, lesson.vehicle)), Gold, style = Stroke(3f))
    impact?.let { point ->
        drawCircle(Color(0xFFFF9C84).copy(alpha = .3f), scale * .6f, screen(point))
        drawCircle(Color(0xFFFF9C84), scale * .19f, screen(point))
        drawCircle(Color.White, scale * .08f, screen(point))
    }
}

private fun DrawScope.drawMapScale(transform: MapTransform) {
    val scale = transform.scale
    val ry = size.height - 13f
    drawLine(Color(0xFF93AAB7), Offset(14f, ry), Offset(14f + scale, ry), 2f)
    drawLine(Color(0xFF93AAB7), Offset(14f, ry - 3f), Offset(14f, ry + 3f), 2f)
    drawLine(Color(0xFF93AAB7), Offset(14f + scale, ry - 3f), Offset(14f + scale, ry + 3f), 2f)
}

private fun DrawScope.drawVehicle(pose: Pose, steering: Float, color: Color, active: Boolean, scale: Float, ox: Float, oy: Float, vehicle: Vehicle = trainingCar) {
    val rear = Offset(ox + pose.x * scale, oy + pose.y * scale)
    translate(rear.x, rear.y) {
        rotate(pose.heading * 180f / PI.toFloat(), Offset.Zero) {
            val w = vehicle.width * scale; val h = vehicle.length * scale
            val top = -vehicle.front * scale; val left = -w / 2
            drawRoundRect(Color.Black.copy(alpha = .22f), Offset(left + 2f, top + 4f), Size(w, h), CornerRadius(scale * .22f))
            for (side in listOf(-1, 1)) for (front in listOf(false, true)) {
                val center = Offset(side * w * .47f, if (front) -vehicle.wheelbase * scale else 0f)
                rotate(if (front) steering * vehicle.maxRoadWheelAngle else 0f, center) {
                    drawRoundRect(Color(0xFF071924), center - Offset(scale * .13f, scale * .3f), Size(scale * .26f, scale * .6f), CornerRadius(scale * .06f))
                }
            }
            drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(scale * .25f))
            drawRoundRect(Color.White.copy(alpha = .14f), Offset(left + w * .08f, top + h * .05f), Size(w * .84f, h * .14f), CornerRadius(scale * .15f))
            drawRoundRect(MapBackground.copy(alpha = .92f), Offset(left + w * .12f, top + h * .24f), Size(w * .76f, h * .23f), CornerRadius(scale * .14f))
            drawRoundRect(MapBackground.copy(alpha = .8f), Offset(left + w * .12f, top + h * .65f), Size(w * .76f, h * .13f), CornerRadius(scale * .10f))
            for (side in listOf(.12f, .78f)) {
                drawRoundRect(Color(0xFFE7F6EB), Offset(left + w * side, top + h * .025f), Size(w * .1f, h * .035f), CornerRadius(2f))
                drawRoundRect(Color(0xFFB84E4D), Offset(left + w * side, top + h * .94f), Size(w * .1f, h * .025f), CornerRadius(2f))
            }
            if (active) { drawCircle(Color.White, scale * .095f, Offset.Zero); drawCircle(MapBackground, scale * .045f, Offset.Zero) }
        }
    }
}
