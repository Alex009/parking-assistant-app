package ru.alex009.apps.parking.assistant

import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlin.math.*
import kotlin.time.TimeSource

private data class SearchNode(val pose: Pose, val cost: Float, val score: Float, val parent: SearchNode?, val steering: Float, val travel: Float)
private class Frontier {
    private val items = mutableListOf<SearchNode>()
    val isNotEmpty get() = items.isNotEmpty()
    fun add(n: SearchNode) {
        items += n; var i = items.lastIndex
        while (i > 0) { val p = (i - 1) / 2; if (items[p].score <= n.score) break; items[i] = items[p]; i = p }; items[i] = n
    }
    fun pop(): SearchNode {
        val first = items[0]; val last = items.removeAt(items.lastIndex)
        if (items.isNotEmpty()) {
            var i = 0
            while (i * 2 + 1 < items.size) {
                var child = i * 2 + 1; if (child + 1 < items.size && items[child + 1].score < items[child].score) child++
                if (last.score <= items[child].score) break
                items[i] = items[child]; i = child
            }; items[i] = last
        }; return first
    }
}
sealed class PlanResult {
    data class Found(val steps: List<Maneuver>, val explored: Int) : PlanResult()
    data class NotFound(val explored: Int) : PlanResult()
}
/** Bounded hybrid A*: low-speed bicycle motion, forward/reverse, dense collision checks.
 * Failure means "no plan found within this search budget", never proof that parking is impossible. */
suspend fun planParking(draft: ParkingDraft, maxExpansions: Int = 18000, maxSeconds: Float = 4f): PlanResult {
    if (draft.problem() != null) return PlanResult.NotFound(0)
    analyticParking(draft)?.let { return PlanResult.Found(it, 0) }
    val lesson = draft.lesson(); val car = draft.vehicle; val goal = lesson.goal
    val started = TimeSource.Monotonic.markNow()
    val points = footprint(draft.initial, car) + footprint(draft.target, car) + draft.barriers.flatMap { it.polygon }
    val x0 = points.minOf { it.x } - 5f; val x1 = points.maxOf { it.x } + 5f
    val y0 = points.minOf { it.y } - 5f; val y1 = points.maxOf { it.y } + 5f
    fun valid(p: Pose) = p.x in x0..x1 && p.y in y0..y1 && !lesson.contact(p)
    fun heuristic(p: Pose): Float = hypot(p.x - draft.target.x, p.y - draft.target.y) +
        abs(angleDifference(p.heading, draft.target.heading)) * car.radius * .35f
    fun key(p: Pose, direction: Float): Long {
        val x = floor((p.x - x0) / .35f).toLong(); val y = floor((p.y - y0) / .35f).toLong()
        val h = floor((atan2(sin(p.heading), cos(p.heading)) + PI.toFloat()) / (2 * PI.toFloat()) * 72).toLong().coerceIn(0, 71)
        return (((x shl 12) + y) * 72 + h) * 2 + if (direction < 0) 1 else 0
    }
    val open = Frontier(); val best = mutableMapOf<Long, Float>()
    open.add(SearchNode(draft.initial, 0f, heuristic(draft.initial), null, 0f, 0f)); var explored = 0
    while (open.isNotEmpty && explored < maxExpansions) {
        if (explored % 64 == 0) { coroutineContext.ensureActive(); if (started.elapsedNow().inWholeMilliseconds > maxSeconds * 1000) break }
        val current = open.pop(); explored++
        if (current.cost > (best[key(current.pose, current.travel)] ?: Float.POSITIVE_INFINITY) + .01f) continue
        if (goal.contains(current.pose)) {
            val path = mutableListOf<SearchNode>(); var node: SearchNode? = current
            while (node?.parent != null) { path += node; node = node.parent }; path.reverse()
            val grouped = mutableListOf<Pair<Float, Float>>()
            for (action in path) {
                val last = grouped.lastOrNull()
                if (last != null && last.first == action.steering && sign(last.second) == sign(action.travel)) grouped[grouped.lastIndex] = last.first to last.second + action.travel
                else grouped += action.steering to action.travel
            }
            return PlanResult.Found(grouped.map { (s, d) ->
                val en = if (d < 0) "Reverse" else "Forward"; val ru = if (d < 0) "Назад" else "Вперёд"
                val degrees = (abs(s) * car.maxHandwheelAngle).roundToInt()
                Maneuver(s, d, "$en · ${if (s == 0f) "wheel centered" else if (s < 0) "wheel $degrees° left" else "wheel $degrees° right"}",
                    "$ru · ${if (s == 0f) "руль прямо" else if (s < 0) "руль $degrees° влево" else "руль $degrees° вправо"}")
            }, explored)
        }
        for (direction in listOf(-1f, 1f)) for (s in listOf(-1f, -.5f, 0f, .5f, 1f)) {
            var next = current.pose; var clear = true
            val length = if (heuristic(current.pose) < 3f) .35f else .7f
            val subdivisions = ceil(length / .035f).toInt()
            repeat(subdivisions) { if (clear) { next = advance(next, length / subdivisions * direction, s, car); if (!valid(next)) clear = false } }
            if (!clear) continue
            val cost = current.cost + length * (if (direction < 0) 1.08f else 1f) +
                (if (current.travel != 0f && sign(current.travel) != direction) .8f else 0f) + abs(s - current.steering) * .12f
            val k = key(next, direction)
            if (cost + .001f >= (best[k] ?: Float.POSITIVE_INFINITY)) continue
            best[k] = cost; open.add(SearchNode(next, cost, cost + heuristic(next) * 1.35f, current, s, length * direction))
        }
    }
    return PlanResult.NotFound(explored)
}

/** Cheap analytic candidates cover the common parallel/bay cases before general search. */
private fun analyticParking(d: ParkingDraft): List<Maneuver>? {
    val car=d.vehicle
    fun move(s:Float, distance:Float)=Maneuver(s,distance,
        "${if(distance<0) "Reverse" else "Forward"} · ${if(abs(s)<.001f) "wheel straight" else "wheel ${(abs(s)*car.maxHandwheelAngle).roundToInt()}° ${if(s<0) "left" else "right"}"}",
        "${if(distance<0) "Назад" else "Вперёд"} · ${if(abs(s)<.001f) "колёса прямо" else "руль ${(abs(s)*car.maxHandwheelAngle).roundToInt()}° ${if(s<0) "влево" else "вправо"}"}")
    fun valid(steps:List<Maneuver>):Boolean {
        val l=d.lesson(steps); var p=d.initial
        for(step in steps) {
            val n=ceil(abs(step.distance)/.035f).toInt().coerceAtLeast(1)
            repeat(n) { p=advance(p,step.distance/n,step.steering,car); if(l.contact(p)) return false }
        }
        return l.goal.contains(p)
    }
    val dx=d.target.x-d.initial.x; val dy=d.target.y-d.initial.y
    val forward=dx*sin(d.initial.heading)-dy*cos(d.initial.heading)
    val lateral=dx*cos(d.initial.heading)+dy*sin(d.initial.heading)
    val delta=angleDifference(d.target.heading,d.initial.heading)
    if(abs(delta)<radians(1f)) {
        if(abs(lateral)<.15f) { val s=listOf(move(0f,forward)); if(valid(s))return s }
        val dir=sign(forward); val side=sign(lateral)
        if(dir!=0f && side!=0f) for(steer in listOf(1f,.85f,.7f,.55f)) {
            val r=car.wheelbase/tan(radians(car.maxRoadWheelAngle)*steer)
            for(i in 2..130) {
                val angle=radians(i*.5f); val middle=(abs(forward)-2*r*sin(angle))/cos(angle)
                if(middle<0f)continue
                val x=2*r*(1-cos(angle))+middle*sin(angle)
                if(abs(x-abs(lateral))>.12f)continue
                val steps=buildList {
                    add(move(side*steer,dir*r*angle)); if(middle>.03f)add(move(0f,dir*middle)); add(move(-side*steer,dir*r*angle))
                }
                if(valid(steps))return steps
            }
        }
    } else if(abs(sin(delta))>.1f) {
        for(dir in listOf(-1f,1f))for(steer in listOf(1f,.85f,.7f,.55f)) {
            val s=sign(delta)*dir*steer; val r=car.wheelbase/tan(radians(car.maxRoadWheelAngle)*steer)
            val arc=advance(d.initial,dir*r*abs(delta),s,car)
            val rx=d.target.x-arc.x; val ry=d.target.y-arc.y
            val ax=sin(d.initial.heading); val ay=-cos(d.initial.heading)
            val bx=sin(d.target.heading); val by=-cos(d.target.heading)
            val det=ax*by-ay*bx
            val before=(rx*by-ry*bx)/det; val after=(ax*ry-ay*rx)/det
            if(abs(before)>20 || abs(after)>20)continue
            val steps=buildList {
                if(abs(before)>.03f)add(move(0f,before));add(move(s,dir*r*abs(delta)));if(abs(after)>.03f)add(move(0f,after))
            }
            if(valid(steps))return steps
        }
    }
    return null
}
