package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

const val APP_DOWNLOAD_URL = "https://play.google.com/store/apps/details?id=dev.icerock.parking.assistant"
internal const val RESULT_IMAGE_WIDTH = 1080
internal const val RESULT_IMAGE_HEIGHT = 1440

/** Freeze the earned result before any asynchronous image encoding or system sharing. */
internal data class ParkingResultSnapshot(val lesson: Lesson, val pose: Pose, val steering: Float,
    val trail: List<Pose>, val stars: Int, val contacts: Int, val changes: Int, val distance: Float) {
    fun scene(): Lesson {
        val points = (trail + lesson.initial + pose).flatMap { footprint(it, lesson.vehicle) }
        return lesson.copy(minX = min(lesson.minX, points.minOf { it.x } - 1f),
            minY = min(lesson.minY, points.minOf { it.y } - 1f),
            maxX = max(lesson.maxX, points.maxOf { it.x } + 1f), maxY = max(lesson.maxY, points.maxOf { it.y } + 1f))
    }
    fun caption(copy: Copy): String = copy.t(T.i_parked_it_in_parking_coach_3_stars_contacts, stars, contacts, changes, copy.title(lesson), APP_DOWNLOAD_URL)
}

internal fun DriveSession.resultSnapshot(): ParkingResultSnapshot {
    require(complete && !demonstration && stars in 1..3 && lesson.goal.contains(pose))
    val path = if (trail.lastOrNull() == pose) trail.toList() else trail + pose
    return ParkingResultSnapshot(lesson, pose, steering, path, stars, hits, changes, distance)
}

/** Fixed export density: image quality and geometry do not depend on the phone or system font size. */
internal fun renderParkingResult(result: ParkingResultSnapshot, copy: Copy, measurer: TextMeasurer): ImageBitmap {
    val image = ImageBitmap(RESULT_IMAGE_WIDTH, RESULT_IMAGE_HEIGHT)
    val density = Density(1f, 1f)
    fun measure(text: String, font: Int, width: Int, bold: Boolean = false) = measurer.measure(
        text = text, style = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = font.sp, lineHeight = (font * 1.2f).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = androidx.compose.ui.text.style.TextAlign.Start),
        constraints = Constraints(maxWidth = width), density = density, layoutDirection = if(copy.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(RESULT_IMAGE_WIDTH.toFloat(), RESULT_IMAGE_HEIGHT.toFloat())) {
        fun label(text: String, x: Float, y: Float, font: Int, color: Color = Ink, bold: Boolean = false, width: Int = 984) {
            val area = minOf(width, RESULT_IMAGE_WIDTH - 48 - x.toInt())
            val layout = measure(text, font, area, bold)
            drawText(layout, color = color, topLeft = Offset(if(copy.rtl) x + area - layout.size.width else x, y))
        }
        drawRect(Paper)
        drawRoundRect(Mint, Offset(48f, 48f), Size(8f, 42f), CornerRadius(4f))
        label("PARKING COACH", 76f, 48f, 28, Mint, true)
        label(copy.t(T.parking_complete), 48f, 101f, 26, Muted)
        val title = copy.title(result.lesson).replace(Regex("\\s+"), " ").trim()
        var titleSize = 40
        var titleLayout = measure(title, titleSize, 984, true)
        while (titleLayout.size.height > 112 && titleSize > 24) { titleSize -= 2; titleLayout = measure(title, titleSize, 984, true) }
        drawText(titleLayout, color = Ink, topLeft = Offset(if(copy.rtl) 1032f - titleLayout.size.width else 48f, 146f))
        repeat(3) { index ->
            val c = Offset(80f + index * 80f, 291f)
            val star = Path().apply {
                repeat(10) { point ->
                    val angle = -PI / 2 + point * PI / 5; val r = if (point % 2 == 0) 31f else 14f
                    val x = c.x + cos(angle).toFloat() * r; val y = c.y + sin(angle).toFloat() * r
                    if (point == 0) moveTo(x, y) else lineTo(x, y)
                }; close()
            }
            if (index < result.stars) drawPath(star, Mint) else drawPath(star, Muted.copy(alpha = .5f), style = Stroke(3f))
        }
        label(copy.t(T.of_3_stars, result.stars), 326f, 262f, 44, Mint, true, 706)
        drawRoundRect(Color.White, Offset(48f, 339f), Size(984f, 85f), CornerRadius(18f))
        val metres = copy.n(result.distance, 1)
        listOf(copy.n(result.contacts) to copy.t(T.contacts),
            copy.n(result.changes) to copy.t(T.direction_changes),
            "$metres ${copy.t(T.m)}" to copy.t(T.distance)).forEachIndexed { index, (value, text) ->
            val x = 68f + index * 328f
            label(value, x, 344f, 32, Ink, true, 288); label(text, x, 386f, 19, Muted, width = 288)
        }
        inset(48f, 448f, 48f, 200f) {
            clipRect { drawParkingMap(result.scene(), result.pose, result.steering, false,
                trail = result.trail, miniature = true, startOutline = result.lesson.initial) }
        }
        label(copy.t(T.outline_start_gold_line_my_path_mint_car_finish),
            48f, 1256f, 21, Muted)
        label(copy.t(T.try_parking_in_parking_coach), 48f, 1312f, 28, Mint, true)
        label(APP_DOWNLOAD_URL, 48f, 1364f, 18, Muted)
    }
    return image
}

internal expect suspend fun shareResultImage(image: ImageBitmap, caption: String)
