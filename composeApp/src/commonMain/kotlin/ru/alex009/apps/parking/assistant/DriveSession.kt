package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.*
import kotlin.math.abs

private data class Snapshot(val pose: Pose, val steering: Float, val distance: Float, val changes: Int, val lastDirection: Int, val stage: Int = 0, val guideTravel: Float = 0f, val followsReference: Boolean = true, val gear: Int = -1)
@Stable class DriveSession(val lesson: Lesson, hintsInitially: Boolean) {
    internal var analytics: DrivingAnalytics? = null
    var pose by mutableStateOf(lesson.initial)
    var steering by mutableStateOf(0f)
    var direction by mutableStateOf(0)
    var gear by mutableStateOf(if ((lesson.steps.firstOrNull()?.distance ?: -1f) < 0) -1 else 1)
    var braking by mutableStateOf(false)
    var slow by mutableStateOf(false)
    var hints by mutableStateOf(hintsInitially)
    var contact by mutableStateOf(false)
    var impact by mutableStateOf<ContactInfo?>(null)
    var boundary by mutableStateOf(false)
    var hits by mutableStateOf(0)
    var distance by mutableStateOf(0f)
    var changes by mutableStateOf(0)
    private var lastDirection = 0
    var demonstration by mutableStateOf(false)
    var demoPlaying by mutableStateOf(false)
    var demoIndex by mutableStateOf(0f)
    var complete by mutableStateOf(false)
    var stars by mutableStateOf(0)
    var guidedStage by mutableStateOf(0)
    var checkpoint by mutableStateOf(false)
    var trail by mutableStateOf(listOf(lesson.initial))
    private var history = mutableListOf(Snapshot(pose, steering, 0f, 0, 0, gear=gear))
    private var historyClock = 0f
    private var demoPause = 0f
    private var guideTravel = 0f
    private var followsReference = true
    private fun resetState() {
        pose = lesson.initial; steering = 0f; direction = 0; contact = false; boundary = false; impact = null
        gear = if ((lesson.steps.firstOrNull()?.distance ?: -1f) < 0) -1 else 1; braking = false
        hits = 0; distance = 0f; changes = 0; lastDirection = 0; demonstration = false; demoPlaying = false
        guideTravel=0f; followsReference=true; demoIndex = 0f; demoPause=0f; complete = false; trail = listOf(pose); guidedStage = 0; checkpoint = false
        history = mutableListOf(Snapshot(pose, steering, 0f, 0, 0, gear=gear)); historyClock = 0f
    }
    fun reset() { analytics?.end("restart"); resetState(); analytics?.start() }
    fun demo() { analytics?.demoStart(); resetState(); demonstration = true; demoPlaying = true }
    fun undo() {
        analytics?.action("rewind")
        if (history.size <= 1) { pose = lesson.initial; steering=0f; gear=if((lesson.steps.firstOrNull()?.distance?:-1f)<0)-1 else 1; distance = 0f; changes = 0; lastDirection = 0; guidedStage = 0; guideTravel=0f; followsReference=true }
        else {
            val index = (history.lastIndex - 25).coerceAtLeast(0); val item = history[index]
            pose = item.pose; steering = item.steering; distance = item.distance; changes = item.changes; lastDirection = item.lastDirection
            guidedStage = item.stage; guideTravel=item.guideTravel; followsReference=item.followsReference; gear=item.gear
            history = history.take(index + 1).toMutableList()
        }
        contact = false; boundary = false; direction = 0; checkpoint = false; impact = null; trail = history.map { it.pose }
    }
    fun seek(index: Float) {
        demoIndex = index.coerceIn(0f, lesson.route.lastIndex.toFloat())
        val point = lesson.route[demoIndex.toInt()]; pose = point.pose; steering = lesson.steps[point.stage].steering
        trail = lesson.route.take(demoIndex.toInt() + 1).filterIndexed { i, _ -> i % 4 == 0 }.map { it.pose }
    }
    fun nudge(direction: Int) {
        if (!contact && !boundary && !complete && !demonstration) move(.15f * direction, .16f, direction)
    }
    private fun move(travel: Float, dt: Float, moving: Int) {
        analytics?.motion(dt)
        if (lastDirection != 0 && lastDirection != moving) changes++
        lastDirection = moving
        val step=lesson.steps.getOrNull(guidedStage)
        val following=hints && followsReference && step!=null && abs(steering-step.steering)<.001f && kotlin.math.sign(travel)==kotlin.math.sign(step.distance)
        val actual=if(following) kotlin.math.sign(travel)*minOf(abs(travel),(abs(step!!.distance)-guideTravel).coerceAtLeast(0f)) else travel
        if(!following) followsReference=false
        val next = advance(pose, actual, steering, lesson.vehicle)
        when {
            lesson.contact(next) -> { contact = true; impact = lesson.contactInfo(next); hits++; direction = 0; analytics?.incident(false) }
            !lesson.inBounds(next) -> { boundary = true; direction = 0; analytics?.incident(true) }
            else -> {
                pose = next; distance += abs(actual); historyClock += dt
                if(following) {
                    guideTravel+=abs(actual)
                    if(guideTravel>=abs(step!!.distance)-.00001f) {
                        if(guidedStage<lesson.steps.lastIndex) guidedStage++
                        guideTravel=0f; checkpoint=true; direction=0
                    }
                } else if (hints && guidedStage < lesson.steps.lastIndex) {
                    val endpoint = lesson.route.last { it.stage == guidedStage }.pose
                    val dx = pose.x - endpoint.x; val dy = pose.y - endpoint.y
                    if (dx * dx + dy * dy < .0016f && abs(angleDifference(pose.heading, endpoint.heading)) < radians(7f)) {
                        guidedStage++; guideTravel=0f; checkpoint = true; direction = 0
                    }
                }
                if (historyClock >= .1f) {
                    historyClock = 0f; history += Snapshot(pose, steering, distance, changes, lastDirection, guidedStage, guideTravel, followsReference, gear)
                    if (history.size > 1800) history.removeAt(1)
                    trail = history.filterIndexed { i, _ -> i % 2 == 0 }.map { it.pose }
                }
            }
        }
    }
    fun tick(dt: Float, finish: (Int) -> Unit) {
        if (complete) return
        if (demonstration) {
            if (demoPlaying) {
                if(demoPause>0f) demoPause-=dt
                else {
                    val stage=lesson.route[demoIndex.toInt()].stage
                    seek(demoIndex + dt * 1.4f / .035f)
                    if(lesson.route[demoIndex.toInt()].stage!=stage) demoPause=.8f
                    if (demoIndex >= lesson.route.lastIndex) { demoPlaying = false; analytics?.action("demo_complete") }
                }
            }
            return
        }
        if (direction != 0 && !braking && !contact && !boundary) move(direction * dt * (if (slow) .5f else .95f), dt, direction)
        else if (direction == 0 && !contact && !boundary && distance > .5f && lesson.goal.contains(pose)) {
            complete = true; stars = when (hits) { 0 -> 3; 1 -> 2; else -> 1 }; analytics?.end("completed"); finish(stars)
        }
    }
}
