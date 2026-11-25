package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.*
import kotlin.math.abs

private data class Snapshot(val pose: Pose, val steering: Float, val distance: Float, val changes: Int, val lastDirection: Int, val stage: Int = 0)
@Stable class DriveSession(val lesson: Lesson, hintsInitially: Boolean) {
    var pose by mutableStateOf(lesson.initial)
    var steering by mutableStateOf(0f)
    var direction by mutableStateOf(0)
    var hints by mutableStateOf(hintsInitially)
    var usedHints by mutableStateOf(hintsInitially)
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
    private var history = mutableListOf(Snapshot(pose, steering, 0f, 0, 0))
    private var historyClock = 0f
    fun reset() {
        pose = lesson.initial; steering = 0f; direction = 0; contact = false; boundary = false; impact = null
        hits = 0; distance = 0f; changes = 0; lastDirection = 0; demonstration = false; demoPlaying = false
        demoIndex = 0f; complete = false; usedHints = hints; trail = listOf(pose); guidedStage = 0; checkpoint = false
        history = mutableListOf(Snapshot(pose, steering, 0f, 0, 0)); historyClock = 0f
    }
    fun demo() { reset(); demonstration = true; demoPlaying = true }
    fun undo() {
        if (history.size <= 1) { pose = lesson.initial; distance = 0f; changes = 0; lastDirection = 0; guidedStage = 0 }
        else {
            val index = (history.lastIndex - 25).coerceAtLeast(0); val item = history[index]
            pose = item.pose; steering = item.steering; distance = item.distance; changes = item.changes; lastDirection = item.lastDirection
            guidedStage = item.stage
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
        if (lastDirection != 0 && lastDirection != moving) changes++
        lastDirection = moving
        val next = advance(pose, travel, steering)
        when {
            lesson.contact(next) -> { contact = true; impact = lesson.contactInfo(next); hits++; direction = 0 }
            !lesson.inBounds(next) -> { boundary = true; direction = 0 }
            else -> {
                pose = next; distance += abs(travel); historyClock += dt
                if (hints && guidedStage < lesson.steps.lastIndex) {
                    val endpoint = lesson.route.last { it.stage == guidedStage }.pose
                    val dx = pose.x - endpoint.x; val dy = pose.y - endpoint.y
                    if (dx * dx + dy * dy < .035f && abs(angleDifference(pose.heading, endpoint.heading)) < radians(7f)) {
                        guidedStage++; checkpoint = true; direction = 0
                    }
                }
                if (historyClock >= .1f) {
                    historyClock = 0f; history += Snapshot(pose, steering, distance, changes, lastDirection, guidedStage)
                    if (history.size > 1800) history.removeAt(1)
                    trail = history.filterIndexed { i, _ -> i % 2 == 0 }.map { it.pose }
                }
            }
        }
    }
    fun tick(dt: Float, finish: (Int) -> Unit) {
        if (complete) return
        if (demonstration) {
            if (demoPlaying) { seek(demoIndex + dt * 1.4f / .035f); if (demoIndex >= lesson.route.lastIndex) demoPlaying = false }
            return
        }
        if (direction != 0 && !contact && !boundary) move(direction * dt * .95f, dt, direction)
        else if (direction == 0 && !contact && !boundary && distance > .5f && lesson.goal.contains(pose)) {
            complete = true; stars = if (hits > 0) 1 else if (usedHints) 2 else 3; finish(stars)
        }
    }
}
