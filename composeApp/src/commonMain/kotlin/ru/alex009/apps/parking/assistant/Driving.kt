package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import kotlin.math.*

/** Metres, radians, rear axle origin. Heading zero points up the map. */
data class Pose(val x: Float, val y: Float, val heading: Float = 0f)
data class Point(val x: Float, val y: Float)
data class Vehicle(val width: Float = 1.8f, val length: Float = 4.4f,
                   val wheelbase: Float = 2.6f, val rearOverhang: Float = .8f,
                   val maxRoadWheelAngle: Float = 35f, val maxHandwheelAngle: Float = 540f) {
    val front: Float get() = length - rearOverhang
    val radius: Float get() = wheelbase / tan(maxRoadWheelAngle * PI.toFloat() / 180f)
}
val trainingCar = Vehicle()
fun radians(degrees: Float) = degrees * PI.toFloat() / 180f
fun angleDifference(a: Float, b: Float): Float = atan2(sin(a - b), cos(a - b))
fun Pose.local(right: Float, forward: Float) = Point(
    x + cos(heading) * right + sin(heading) * forward,
    y + sin(heading) * right - cos(heading) * forward)

/** Exact integration of the low-speed bicycle model for a constant steering input. */
fun advance(pose: Pose, distance: Float, steering: Float, vehicle: Vehicle = trainingCar): Pose {
    val curvature = tan(radians(vehicle.maxRoadWheelAngle) * steering.coerceIn(-1f, 1f)) / vehicle.wheelbase
    if (abs(curvature) < .00001f) return pose.copy(
        x = pose.x + distance * sin(pose.heading), y = pose.y - distance * cos(pose.heading))
    val next = pose.heading + distance * curvature
    return Pose(pose.x + (cos(pose.heading) - cos(next)) / curvature,
        pose.y + (sin(pose.heading) - sin(next)) / curvature,
        atan2(sin(next), cos(next)))
}
fun footprint(pose: Pose, vehicle: Vehicle = trainingCar): List<Point> = listOf(
    pose.local(-vehicle.width / 2, vehicle.front), pose.local(vehicle.width / 2, vehicle.front),
    pose.local(vehicle.width / 2, -vehicle.rearOverhang), pose.local(-vehicle.width / 2, -vehicle.rearOverhang))

/** Separating axis theorem, including rotated cars and narrow corner contacts. */
fun overlaps(a: List<Point>, b: List<Point>): Boolean {
    if (a.maxOf { it.x } <= b.minOf { it.x } || b.maxOf { it.x } <= a.minOf { it.x } ||
        a.maxOf { it.y } <= b.minOf { it.y } || b.maxOf { it.y } <= a.minOf { it.y }) return false
    for (polygon in listOf(a, b)) for (i in polygon.indices) {
        val p = polygon[i]; val q = polygon[(i + 1) % polygon.size]
        val nx = -(q.y - p.y); val ny = q.x - p.x
        var aMin=Float.POSITIVE_INFINITY; var aMax=Float.NEGATIVE_INFINITY
        var bMin=Float.POSITIVE_INFINITY; var bMax=Float.NEGATIVE_INFINITY
        for (point in a) { val v=point.x*nx+point.y*ny; aMin=min(aMin,v); aMax=max(aMax,v) }
        for (point in b) { val v=point.x*nx+point.y*ny; bMin=min(bMin,v); bMax=max(bMax,v) }
        if (aMax <= bMin + .00001f || bMax <= aMin + .00001f) return false
    }; return true
}
data class Barrier(val x: Float, val y: Float, val width: Float, val height: Float, val car: Boolean = false, val angle: Float = 0f) {
    val polygon: List<Point> by lazy {
        val center = Pose(x + width / 2, y + height / 2, angle)
        listOf(center.local(-width / 2, height / 2), center.local(width / 2, height / 2),
            center.local(width / 2, -height / 2), center.local(-width / 2, -height / 2))
    }
}
data class ParkingGoal(val pose: Pose, val width: Float = 2.6f, val length: Float = 5.5f, val vehicle: Vehicle = trainingCar) {
    val center: Point get() = pose.local(0f, (vehicle.front - vehicle.rearOverhang) / 2)
    fun contains(p: Pose): Boolean {
        if (abs(angleDifference(p.heading, pose.heading)) > radians(9f)) return false
        return footprint(p, vehicle).all {
            val dx = it.x - center.x; val dy = it.y - center.y
            abs(dx * cos(pose.heading) + dy * sin(pose.heading)) <= width / 2 &&
                abs(dx * sin(pose.heading) - dy * cos(pose.heading)) <= length / 2
        }
    }
}
data class Maneuver(val steering: Float, val distance: Float, val instruction: LocalizedText)
data class RoutePoint(val pose: Pose, val stage: Int)
data class ContactInfo(val point: Point, val corner: Int, val car: Boolean)
data class Lesson(val id: String, val number: Int, val title: LocalizedText,
    val description: LocalizedText, val initial: Pose, val goal: ParkingGoal,
    val barriers: List<Barrier>, val steps: List<Maneuver>,
    val minX: Float, val minY: Float, val maxX: Float, val maxY: Float,
    val vehicle: Vehicle = trainingCar, val custom: Boolean = false) {
    val route: List<RoutePoint> by lazy {
        val result = mutableListOf(RoutePoint(initial, 0)); var p = initial
        steps.forEachIndexed { index, step ->
            val count = ceil(abs(step.distance) / .035f).toInt().coerceAtLeast(1)
            repeat(count) { p = advance(p, step.distance / count, step.steering, vehicle); result += RoutePoint(p, index) }
        }; result
    }
    fun contact(p: Pose): Boolean = barriers.any { overlaps(footprint(p, vehicle), it.polygon) }
    fun contactInfo(p: Pose): ContactInfo? {
        val body = footprint(p, vehicle)
        val barrier = barriers.firstOrNull { overlaps(body, it.polygon) } ?: return null
        val corner = body.indices.minBy { i ->
            val point = body[i]
            val dx = point.x - point.x.coerceIn(barrier.x, barrier.x + barrier.width)
            val dy = point.y - point.y.coerceIn(barrier.y, barrier.y + barrier.height)
            dx * dx + dy * dy
        }
        val point = body[corner]
        return ContactInfo(Point(point.x.coerceIn(barrier.x, barrier.x + barrier.width),
            point.y.coerceIn(barrier.y, barrier.y + barrier.height)), corner, barrier.car)
    }
    fun inBounds(p: Pose): Boolean = custom || footprint(p, vehicle).all { it.x >= minX && it.x <= maxX && it.y >= minY && it.y <= maxY }
    fun nearestStage(p: Pose): Int = route.minBy { val dx = it.pose.x - p.x; val dy = it.pose.y - p.y
        dx * dx + dy * dy + abs(angleDifference(p.heading, it.pose.heading)) }.stage
}

private fun parked(x: Float, rearY: Float) = Barrier(x - .9f, rearY - trainingCar.front, 1.8f, 4.4f, true)
fun parallelLesson(tight: Boolean = false, dailyOffset: Float = 0f): Lesson {
    val r = trainingCar.radius; val turn = radians(45f); val end = Pose(2.2f, 2.6f)
    val start = Pose(end.x - 2 * r * (1 - cos(turn)), end.y - 2 * r * sin(turn) - dailyOffset)
    val steps = buildList {
        if (dailyOffset > 0) add(Maneuver(0f, -dailyOffset, T.reverse_straight_to_the_turning_point))
        add(Maneuver(1f, -r * turn, T.reverse_slowly_with_the_wheel_fully_right))
        add(Maneuver(-1f, -r * turn, T.keep_reversing_turn_the_wheel_fully_left))
    }
    return Lesson(if (tight) "parallel-tight" else "parallel", if (tight) 5 else 2, if (tight) T.a_tighter_space else T.parallel_parking, if (tight) T.same_maneuver_smaller_margins else T.learn_when_to_turn_and_countersteer, start, ParkingGoal(end, if (tight) 2.3f else 2.7f, if (tight) 5.2f else 6f), listOf(parked(2.2f, if (tight) -4f else -4.2f), parked(2.2f, if (tight) 7.6f else 8.4f),
            Barrier(3.65f, -9f, .25f, 20f)), steps, -4.5f, -8.4f, 4.4f, 10f)
}
fun lessons(): List<Lesson> {
    val r = trainingCar.radius; val quarter = r * PI.toFloat() / 2
    val parallel = parallelLesson()
    val exitSteps = parallel.steps.reversed().map { it.copy(distance = -it.distance,
        instruction = if (it.steering < 0) T.drive_forward_steering_left_watch_the_front_corner else T.drive_forward_steering_right_to_straighten) }
    return listOf(
        Lesson("first-move", 1, T.your_first_parking, T.reverse_into_the_green_space_take_your_time, Pose(0f, -2.8f), ParkingGoal(Pose(0f, 2.6f), 3f, 6f), listOf(parked(-3f, 2.6f), parked(3f, 2.6f)), listOf(Maneuver(0f, -5.4f, T.keep_the_wheel_centered_and_hold_reverse)), -5f, -7.5f, 5f, 7f),
        parallel,
        Lesson("reverse-bay", 3, T.reverse_into_a_bay, T.make_room_to_turn_then_straighten_up, Pose(1.3f + r, 3.2f - r - 2f, PI.toFloat() / 2), ParkingGoal(Pose(1.3f, 3.2f)), listOf(parked(-1.5f, 3.2f), parked(4.1f, 3.2f)), listOf(Maneuver(1f, -quarter, T.reverse_with_the_wheel_right_until_you_face_the),
                Maneuver(0f, -2f, T.center_the_wheel_and_reverse_into_the_green_space)), -4f, -6f, 10f, 6f),
        Lesson("forward-bay", 4, T.forward_into_a_bay, T.watch_the_front_swing_as_you_enter, Pose(1.3f - r, 3.2f + r + 2.4f, PI.toFloat() / 2), ParkingGoal(Pose(1.3f, 3.2f)), listOf(parked(-1.5f, 2.5f), parked(4.1f, 2.5f)), listOf(Maneuver(-1f, quarter, T.drive_forward_with_the_wheel_left_to_face_the),
                Maneuver(0f, 2.4f, T.center_the_wheel_and_drive_into_the_green_space)), -5f, -3f, 8f, 11.5f),
        parallelLesson(true),
        Lesson("pull-out", 6, T.leave_a_tight_space, T.learn_how_the_front_of_the_car_swings_out, parallel.goal.pose, ParkingGoal(parallel.initial, 3f, 6f), parallel.barriers, exitSteps, parallel.minX, parallel.minY, parallel.maxX, parallel.maxY)
    )
}
fun dailyLesson(day: String): Lesson {
    val seed = day.fold(0) { sum, c -> (sum * 31 + c.code) and 0x7fffffff }
    val candidates = lessons().drop(1)
    var base = candidates[seed % candidates.size]
    if ((seed / candidates.size) % 2 == 1) base = base.mirrored()
    val extra = .15f + (seed % 4) * .15f
    val direction = sign(base.steps.first().distance)
    val initial = advance(base.initial, -extra * direction, 0f)
    val initialBody = footprint(initial)
    return base.copy(id = "daily-$day", number = 0, title = T.today_s_parking,
        initial = initial, steps = listOf(Maneuver(0f, extra * direction, if (direction < 0) T.reverse_straight_to_the_turning_point else T.drive_straight_to_the_turning_point)) + base.steps,
        minX = min(base.minX, initialBody.minOf { it.x } - .5f), maxX = max(base.maxX, initialBody.maxOf { it.x } + .5f),
        minY = min(base.minY, initialBody.minOf { it.y } - .5f), maxY = max(base.maxY, initialBody.maxOf { it.y } + .5f),
        description = T.a_fresh_starting_point_can_you_park_without_hints)
}
fun Lesson.mirrored(): Lesson {
    fun mirror(p: Pose) = p.copy(x = -p.x, heading = -p.heading)
    return copy(initial = mirror(initial), goal = goal.copy(pose = mirror(goal.pose)),
        barriers = barriers.map { it.copy(x = -it.x - it.width, angle = -it.angle) },
        steps = steps.map { it.copy(steering = -it.steering, instruction = it.instruction.mirrored()) },
        minX = -maxX, maxX = -minX)
}
