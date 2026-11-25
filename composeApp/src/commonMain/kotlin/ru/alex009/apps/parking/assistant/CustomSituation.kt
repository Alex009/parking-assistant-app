package ru.alex009.apps.parking.assistant

import kotlin.math.*

data class ParkingDraft(val vehicle: Vehicle, val initial: Pose, val target: Pose,
    val targetWidth: Float, val targetLength: Float, val barriers: List<Barrier>) {
    fun lesson(steps: List<Maneuver> = emptyList()): Lesson = Lesson("custom", 0, "My parking", "Моя парковка",
        "A rehearsal of your layout, using approximate measurements.", "Репетиция твоей ситуации по приблизительным размерам.",
        initial, ParkingGoal(target, targetWidth, targetLength, vehicle), barriers, steps,
        -15f, -15f, 15f, 15f, vehicle, custom = true).fitBounds(2.5f)
    fun problem(): String? = when {
        lesson().contact(initial) -> "start-contact"
        barriers.any { overlaps(footprint(target, vehicle), it.polygon) } -> "goal-contact"
        ParkingGoal(target, targetWidth, targetLength, vehicle).contains(initial) -> "already-parked"
        else -> null
    }
    fun encode(): String = listOf("2", listOf(vehicle.width, vehicle.length, vehicle.wheelbase, vehicle.rearOverhang, vehicle.maxRoadWheelAngle, vehicle.maxHandwheelAngle).joinToString(","),
        listOf(initial.x, initial.y, initial.heading).joinToString(","), listOf(target.x, target.y, target.heading, targetWidth, targetLength).joinToString(","),
        barriers.joinToString(";") { listOf(it.x, it.y, it.width, it.height, if (it.car) 1f else 0f, it.angle).joinToString(",") }).joinToString("|")
    companion object {
        fun preset(index: Int): ParkingDraft {
            val l = lessons()[when (index) { 1 -> 2; 2 -> 3; else -> 1 }]
            return ParkingDraft(l.vehicle, l.initial, l.goal.pose, l.goal.width, l.goal.length, l.barriers)
        }
        fun decode(raw: String?): ParkingDraft? = try {
            val p = raw.orEmpty().split('|'); require(p.size == 5 && p[0] in listOf("1", "2"))
            fun values(s: String, count: Int) = s.split(',').map { it.toFloat().also { f -> require(f.isFinite() && abs(f) < 1000) } }.also { require(it.size == count) }
            val v = values(p[1], if (p[0] == "1") 5 else 6); val a = values(p[2], 3); val b = values(p[3], 5)
            require(v[0] in 1.4f..2.5f && v[1] in 3f..6f && v[2] in 1.9f..4f && v[3] in .4f..1.3f && v[4] in 10f..55f && (v.getOrNull(5) ?: 540f) in 360f..720f)
            require(abs(a[0]) <= 100 && abs(a[1]) <= 100 && abs(b[0]) <= 100 && abs(b[1]) <= 100)
            require(v[1] > v[2] + v[3] && b[3] >= v[0] && b[3] <= 8f && b[4] >= v[1] && b[4] <= 12f)
            val obs = if (p[4].isEmpty()) emptyList() else p[4].split(';').also { require(it.size <= 20) }.map {
                val c = values(it, 6); require(c[2] in .2f..20f && c[3] in .2f..25f)
                Barrier(c[0], c[1], c[2], c[3], c[4] == 1f, c[5])
            }
            ParkingDraft(Vehicle(v[0], v[1], v[2], v[3], v[4], v.getOrNull(5) ?: 540f), Pose(a[0], a[1], a[2]), Pose(b[0], b[1], b[2]), b[3], b[4], obs)
        } catch (_: Exception) { null }
    }
}

fun inside(point: Point, polygon: List<Point>): Boolean {
    var positive = false; var negative = false
    for (i in polygon.indices) {
        val a = polygon[i]; val b = polygon[(i + 1) % polygon.size]
        val cross = (b.x - a.x) * (point.y - a.y) - (b.y - a.y) * (point.x - a.x)
        if (cross > 0) positive = true else if (cross < 0) negative = true
    }
    return !(positive && negative)
}
fun ParkingGoal.polygon(): List<Point> = Pose(center.x, center.y, pose.heading).let { p ->
    listOf(p.local(-width / 2, length / 2), p.local(width / 2, length / 2), p.local(width / 2, -length / 2), p.local(-width / 2, -length / 2)) }
