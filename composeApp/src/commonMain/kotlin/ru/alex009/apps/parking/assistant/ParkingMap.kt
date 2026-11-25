package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    modifier: Modifier = Modifier, description: String = "", impact: Point? = null) {
    Canvas(modifier.semantics { contentDescription = description }) {
        drawRect(MapBackground)
        val pad = if (miniature) 10f else 18f
        val scale = min((size.width - 2 * pad) / (lesson.maxX - lesson.minX),
            (size.height - 2 * pad) / (lesson.maxY - lesson.minY))
        val ox = (size.width - (lesson.maxX - lesson.minX) * scale) / 2 - lesson.minX * scale
        val oy = (size.height - (lesson.maxY - lesson.minY) * scale) / 2 - lesson.minY * scale
        fun screen(p: Point) = Offset(ox + p.x * scale, oy + p.y * scale)
        fun polygon(points: List<Point>) = Path().apply {
            points.forEachIndexed { i, p -> val v = screen(p); if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y) }; close()
        }
        for (x in floor(lesson.minX).toInt()..ceil(lesson.maxX).toInt())
            drawLine(Color(0xFF234253), screen(Point(x.toFloat(), lesson.minY)), screen(Point(x.toFloat(), lesson.maxY)), .6f)
        for (y in floor(lesson.minY).toInt()..ceil(lesson.maxY).toInt())
            drawLine(Color(0xFF234253), screen(Point(lesson.minX, y.toFloat())), screen(Point(lesson.maxX, y.toFloat())), .6f)
        val g = lesson.goal; val c = g.center; val gp = Pose(c.x, c.y, g.pose.heading)
        val target = listOf(gp.local(-g.width / 2, g.length / 2), gp.local(g.width / 2, g.length / 2),
            gp.local(g.width / 2, -g.length / 2), gp.local(-g.width / 2, -g.length / 2))
        drawPath(polygon(target), BrightMint.copy(alpha = .13f))
        drawPath(polygon(target), BrightMint, style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        val tc = screen(c)
        drawCircle(BrightMint.copy(alpha = .17f), scale * .45f, tc)
        drawLine(BrightMint, tc + Offset(-scale * .18f, 0f), tc + Offset(-scale * .03f, scale * .15f), 2f, StrokeCap.Round)
        drawLine(BrightMint, tc + Offset(-scale * .03f, scale * .15f), tc + Offset(scale * .24f, -scale * .17f), 2f, StrokeCap.Round)
        lesson.barriers.forEach { b ->
            if (b.car) drawVehicle(Pose(b.x + b.width / 2, b.y + trainingCar.front), 0f, Color(0xFF6F8797), false, scale, ox, oy)
            else drawRoundRect(Color(0xFF9DAFBA), screen(Point(b.x, b.y)), Size(b.width * scale, b.height * scale), CornerRadius(3f))
        }
        if (hints) {
            val reference = Path()
            lesson.route.forEachIndexed { i, p -> val v = screen(Point(p.pose.x, p.pose.y))
                if (i == 0) reference.moveTo(v.x, v.y) else reference.lineTo(v.x, v.y) }
            drawPath(reference, BrightMint.copy(alpha = .40f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f))))
            for (direction in listOf(-1f, 1f)) {
                var predicted = pose; val left = Path(); val right = Path()
                repeat(65) { i ->
                    val corners = footprint(predicted); val l = screen(corners[0]); val rr = screen(corners[1])
                    if (i == 0) { left.moveTo(l.x, l.y); right.moveTo(rr.x, rr.y) }
                    else { left.lineTo(l.x, l.y); right.lineTo(rr.x, rr.y) }
                    predicted = advance(predicted, direction * .05f, steering)
                }
                drawPath(left, Gold.copy(alpha = .5f), style = Stroke(1.4f))
                drawPath(right, Gold.copy(alpha = .5f), style = Stroke(1.4f))
            }
        }
        if (trail.size > 1) {
            val path = Path()
            trail.forEachIndexed { i, p -> val v = screen(Point(p.x, p.y))
                if (i == 0) path.moveTo(v.x, v.y) else path.lineTo(v.x, v.y) }
            drawPath(path, Color.White.copy(alpha = .35f), style = Stroke(2.5f, cap = StrokeCap.Round))
        }
        drawVehicle(pose, steering, if (contact) Color(0xFFFF9C84) else BrightMint, true, scale, ox, oy)
        impact?.let { point ->
            drawCircle(Color(0xFFFF9C84).copy(alpha = .3f), scale * .6f, screen(point))
            drawCircle(Color(0xFFFF9C84), scale * .19f, screen(point))
            drawCircle(Color.White, scale * .08f, screen(point))
        }
        if (!miniature) {
            val ry = size.height - 13f
            drawLine(Color(0xFF93AAB7), Offset(14f, ry), Offset(14f + scale, ry), 2f)
            drawLine(Color(0xFF93AAB7), Offset(14f, ry - 3f), Offset(14f, ry + 3f), 2f)
            drawLine(Color(0xFF93AAB7), Offset(14f + scale, ry - 3f), Offset(14f + scale, ry + 3f), 2f)
        }
    }
}
private fun DrawScope.drawVehicle(pose: Pose, steering: Float, color: Color, active: Boolean, scale: Float, ox: Float, oy: Float) {
    val rear = Offset(ox + pose.x * scale, oy + pose.y * scale)
    rotate(pose.heading * 180f / PI.toFloat(), rear) {
        val w = trainingCar.width * scale; val h = trainingCar.length * scale
        val top = rear.y - trainingCar.front * scale; val left = rear.x - w / 2
        drawRoundRect(Color.Black.copy(alpha = .22f), Offset(left + 2f, top + 4f), Size(w, h), CornerRadius(scale * .22f))
        for (side in listOf(-1, 1)) for (front in listOf(false, true)) {
            val center = Offset(rear.x + side * w * .47f, rear.y - if (front) trainingCar.wheelbase * scale else 0f)
            rotate(if (front) steering * trainingCar.maxRoadWheelAngle else 0f, center) {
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
        if (active) { drawCircle(Color.White, scale * .095f, rear); drawCircle(MapBackground, scale * .045f, rear) }
    }
}
