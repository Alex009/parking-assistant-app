package ru.alex009.apps.parking.assistant

import kotlin.math.*

const val CHAPTER_SIZE = 10
private class LevelRandom(seed: Int) {
    private var state = seed.toUInt() xor 0x9e3779b9u
    fun unit(): Float { state = state xor (state shl 13); state = state xor (state shr 17); state = state xor (state shl 5)
        return (state and 0xffffffu).toFloat() / 16777216f }
    fun between(a: Float, b: Float) = a + (b - a) * unit()
    fun pick(count: Int) = (unit() * count).toInt().coerceAtMost(count - 1)
}
fun campaignIndex(id: String): Int? = id.removePrefix("route1-").takeIf { id.startsWith("route1-") }?.toIntOrNull()?.takeIf { it >= 0 }
fun chapterName(index: Int, copy: Copy) = cityTheme(index).title(copy)

fun campaignTitle(index: Int, copy: Copy) = copy.t("Block ${index + 1}", "Квартал ${index + 1}")

// Consume the same seed prefix for both the map label and the full driving scene.
// Reading a stop's name must not build routes, footprints or collision geometry.
private class CampaignSeed(index: Int) {
    init { require(index >= 0) }
    val random = LevelRandom(index * 1664525 + 1013904223)
    val vehicle = if (index < 10) trainingCar else listOf(
        trainingCar, Vehicle(1.74f, 4.05f, 2.45f, .72f), Vehicle(1.94f, 4.78f, 2.8f, .88f))[random.pick(3)]
    val kind = if (index == 0) 0 else if (index < 6) index else 1 + random.pick(6)
}
private fun campaignNames(kind: Int): Pair<String, String> = when (kind) {
    0 -> "The first small win" to "Первая маленькая победа"
    1 -> "Along the curb" to "Вдоль бордюра"
    2 -> "Reverse between cars" to "Задним ходом между машинами"
    3 -> "Enter nose first" to "Заехать передом"
    4 -> "A little more precision" to "Чуть больше точности"
    5 -> "Find your way out" to "Выбраться с парковки"
    else -> "An angled parking bay" to "Парковка под углом"
}
fun campaignLessonTitle(index: Int, copy: Copy): String {
    val names = campaignNames(CampaignSeed(index).kind)
    return copy.t(names.first, names.second)
}

/** Construct a valid maneuver first, then place obstacles outside its swept body.
 * The versioned seed is stable. No catalog limit, network, retries or random unsolvable layouts. */
fun campaignLesson(index: Int): Lesson {
    val seed = CampaignSeed(index)
    val random = seed.random
    val difficulty = min(index / 120f, 1f)
    val vehicle = seed.vehicle
    val kind = seed.kind
    val steering = if (index < 10) 1f else random.between(.83f, 1f)
    val radius = vehicle.wheelbase / tan(radians(vehicle.maxRoadWheelAngle) * steering)
    val turn = radians(random.between(38f, 49f))
    val extra = random.between(.2f, 1.3f)
    val start = when (kind) {
        2, 3, 6 -> Pose(0f, 0f, PI.toFloat() / 2)
        else -> Pose(0f, 0f)
    }
    val steps = when (kind) {
        0 -> listOf(Maneuver(0f, -random.between(4f, 5.4f), "Keep the wheels straight and hold the pedal in R", "Колёса прямо, выбери R и удерживай газ"))
        2, 6 -> listOf(Maneuver(steering, -radius * (if(kind==6) PI.toFloat()/3 else PI.toFloat()/2), "Reverse, wheel right, until you face the bay", "Назад, руль вправо, пока не встанешь вдоль бокса"),
            Maneuver(0f, -(1.8f + extra), "Straighten the wheel and reverse into the bay", "Выпрями руль и сдай назад в бокс"))
        3 -> listOf(Maneuver(-steering, radius * PI.toFloat() / 2, "Drive forward and turn left toward the bay", "Вперёд, руль влево, чтобы встать вдоль бокса"),
            Maneuver(0f, 2.5f + extra, "Straighten the wheel and enter the bay", "Выпрями руль и заезжай в бокс"))
        else -> listOf(Maneuver(steering, -radius * turn, "Reverse with the wheel to the right", "Сдавай назад с рулём вправо"),
            Maneuver(0f, -extra * .45f, "Straighten the wheels and reverse a little", "Выпрями колёса и немного сдай назад"),
            Maneuver(-steering, -radius * turn, "Reverse with the wheel left to straighten the car", "Продолжай назад с рулём влево, чтобы выровнять машину"))
    }
    var end = start; steps.forEach { end = advance(end, it.distance, it.steering, vehicle) }
    val base = Lesson("route1-$index", 0, "", "", "", "", start,
        ParkingGoal(end, vehicle.width + (if(kind==4) random.between(.4f,.7f) else random.between(.55f - difficulty * .15f, 1.15f - difficulty * .3f)),
            vehicle.length + random.between(.8f, 1.7f), vehicle), emptyList(), steps, -20f, -20f, 20f, 20f, vehicle)
    val bodyPath = base.route.map { footprint(it.pose, vehicle) }
    val obstacles = mutableListOf<Barrier>()
    fun addSafe(candidate: Barrier, shiftX: Float, shiftY: Float) {
        var b = candidate
        repeat(65) {
            val padded=b.copy(x=b.x-.12f,y=b.y-.12f,width=b.width+.24f,height=b.height+.24f)
            if (bodyPath.none { overlaps(it, padded.polygon) } && obstacles.none { overlaps(it.polygon, b.polygon) }) {
                obstacles += b; return
            }
            b = b.copy(x = b.x + shiftX, y = b.y + shiftY)
        }
    }
    val neighborWidth = random.between(1.65f, 1.95f); val neighborLength = random.between(4f, 4.8f)
    val rear = end.y + vehicle.rearOverhang
    val front = end.y - vehicle.front
    if (kind in listOf(1, 4, 5)) {
        val margin = random.between(.4f + (1 - difficulty) * .3f, 1.2f)
        addSafe(Barrier(end.x - neighborWidth / 2, front - margin - neighborLength, neighborWidth, neighborLength, true), 0f, -.16f)
        addSafe(Barrier(end.x - neighborWidth / 2, rear + margin, neighborWidth, neighborLength, true), 0f, .16f)
    } else {
        val gap = vehicle.width / 2 + random.between(.45f, .8f)
        for(side in listOf(-1f,1f)) {
            val center=end.local(side*(gap+neighborWidth/2),(vehicle.front-vehicle.rearOverhang)/2+random.between(-.4f,.4f))
            addSafe(Barrier(center.x-neighborWidth/2,center.y-neighborLength/2,neighborWidth,neighborLength,true,end.heading),
                side*cos(end.heading)*.16f,side*sin(end.heading)*.16f)
        }
    }
    // A curb and occasional columns change clearance, with the same constructive safety test.
    if (index > 4) {
        val path = bodyPath.flatten(); val maxX = path.maxOf { it.x }
        addSafe(Barrier(maxX + random.between(.25f, .8f), path.minOf { it.y } - 1f, .22f,
            path.maxOf { it.y } - path.minOf { it.y } + 2f), .15f, 0f)
        if (index > 15 && random.pick(3) != 0) {
            val p = bodyPath[random.pick(bodyPath.size)].first()
            addSafe(Barrier(p.x - random.between(1f, 2f), p.y + random.between(-1f, 1f), .4f, .4f), -.17f, 0f)
        }
    }
    val names = campaignNames(kind)
    var lesson = base.copy(barriers = obstacles, en = names.first, ru = names.second,
        detailEn = "A new layout. Watch the corners and take your time.", detailRu = "Новая расстановка. Следи за углами и не спеши.")
    if (kind == 5) lesson = lesson.copy(initial = end, goal = ParkingGoal(start, vehicle.width + 1f, vehicle.length + 1.7f, vehicle),
        steps = steps.reversed().map { it.copy(distance = -it.distance,
            en = if (it.steering < 0) "Forward, wheel left; watch the front corner" else if (it.steering > 0) "Forward, wheel right to straighten" else "Move forward with the wheels straight",
            ru = if (it.steering < 0) "Вперёд, руль влево; следи за передним углом" else if (it.steering > 0) "Вперёд, руль вправо, чтобы выровняться" else "Вперёд с прямыми колёсами") })
    if (index > 0 && random.pick(2) == 1) lesson = lesson.mirrored()
    if(index>25) lesson=lesson.rotated(random.pick(4)*PI.toFloat()/2)
    return lesson.fitBounds()
}
fun Lesson.fitBounds(margin: Float = 1f): Lesson {
    val points = (route.map { footprint(it.pose, vehicle) }.flatten() + barriers.flatMap { it.polygon } + footprint(goal.pose, vehicle))
    return copy(minX = points.minOf { it.x } - margin, minY = points.minOf { it.y } - margin,
        maxX = points.maxOf { it.x } + margin, maxY = points.maxOf { it.y } + margin)
}

private fun Lesson.rotated(angle:Float):Lesson {
    fun rotate(p:Point)=Point(p.x*cos(angle)-p.y*sin(angle),p.x*sin(angle)+p.y*cos(angle))
    fun pose(p:Pose):Pose {val t=rotate(Point(p.x,p.y));return Pose(t.x,t.y,p.heading+angle)}
    return copy(initial=pose(initial),goal=goal.copy(pose=pose(goal.pose)),barriers=barriers.map {
        val c=rotate(Point(it.x+it.width/2,it.y+it.height/2));it.copy(x=c.x-it.width/2,y=c.y-it.height/2,angle=it.angle+angle)
    })
}
