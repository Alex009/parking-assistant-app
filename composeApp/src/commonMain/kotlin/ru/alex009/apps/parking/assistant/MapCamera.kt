package ru.alex009.apps.parking.assistant

import kotlin.math.min

data class MapCamera(val x: Float, val y: Float, val zoom: Float = 1f) {
    companion object { fun fit(l: Lesson) = MapCamera((l.minX + l.maxX) / 2, (l.minY + l.maxY) / 2) }
}
data class MapTransform(val scale: Float, val ox: Float, val oy: Float) {
    fun screen(p: Point) = Point(ox + p.x * scale, oy + p.y * scale)
    fun world(x: Float, y: Float) = Point((x - ox) / scale, (y - oy) / scale)
}
fun mapTransform(l: Lesson, width: Float, height: Float, camera: MapCamera? = null, pad: Float = 18f): MapTransform {
    val c = camera ?: MapCamera.fit(l)
    val s = (min((width - 2 * pad).coerceAtLeast(1f) / (l.maxX - l.minX).coerceAtLeast(1f),
        (height - 2 * pad).coerceAtLeast(1f) / (l.maxY - l.minY).coerceAtLeast(1f)) * c.zoom).coerceAtLeast(.1f)
    return MapTransform(s, width / 2 - c.x * s, height / 2 - c.y * s)
}
