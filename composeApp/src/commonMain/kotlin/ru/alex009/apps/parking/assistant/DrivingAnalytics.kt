package ru.alex009.apps.parking.assistant

import kotlin.math.roundToLong
import kotlin.time.TimeSource

internal class DrivingAnalytics(private val session: DriveSession, private val entryPoint: String,
    private val now: () -> Long = run { val origin = TimeSource.Monotonic.markNow(); { origin.elapsedNow().inWholeMilliseconds } }) {
    private val context = session.lesson.analyticsContext()
    private var attempt = 0L
    private var attemptId = ""
    private var active = false
    private var foreground = true
    private var since: Long? = null
    private var elapsed = 0L
    private var moved = false
    private var driveMs = 0.0
    private var rewinds = 0L
    private var boundaries = 0L
    private var hintsUsed = false
    private var slowUsed = false
    private var hintOpens = 0L
    private var demoUsed = false
    private var generation = Analytics.generation
    private val firstActions = mutableSetOf<String>()
    fun start() {
        generation = Analytics.generation; firstActions.clear()
        attemptId = kotlin.random.Random.nextLong().toULong().toString(16)
        attempt++; active = true; elapsed = 0; since = if (foreground) now() else null
        moved = false; driveMs = 0.0; rewinds = 0; boundaries = 0; hintOpens = 0
        hintsUsed = session.hints; slowUsed = session.slow
        emit("level_start"); Analytics.checkpoint(snapshot("level_interrupted"))
    }
    private fun snapshot(name: String, outcome: String? = null): AnalyticsEvent {
        val time = elapsed + (since?.let { (now() - it).coerceAtLeast(0) } ?: 0)
        return AnalyticsEvent(name, context.strings + mapOf("entry_point" to entryPoint, "attempt_id" to attemptId) +
            (outcome?.let { mapOf("outcome" to it, "success" to if(it == "completed") "true" else "false") } ?: emptyMap()),
            context.integers + mapOf("attempt" to attempt, "elapsed_ms" to time, "drive_ms" to driveMs.roundToLong(),
                "contacts" to session.hits.toLong(), "boundary_count" to boundaries, "rewinds" to rewinds,
                "direction_changes" to session.changes.toLong(), "distance_cm" to (session.distance * 100).roundToLong(),
                "stars" to session.stars.toLong(), "hints_used" to if(hintsUsed) 1L else 0L,
                "slow_used" to if(slowUsed) 1L else 0L, "demo_used" to if(demoUsed) 1L else 0L,
                "hint_opens" to hintOpens, "step" to (session.guidedStage + 1).toLong()))
    }
    private fun emit(name: String, outcome: String? = null) {
        if (generation == Analytics.generation) Analytics.emit(snapshot(name, outcome))
    }
    fun end(outcome: String) {
        if (!active) return
        emit("level_end", outcome); active = false; since = null; Analytics.checkpoint(null)
    }
    fun foreground(value: Boolean) {
        if (foreground == value) return
        foreground = value
        if (!active) return
        if (value) { since = now(); emit("level_resume") }
        else {
            elapsed += since?.let { (now() - it).coerceAtLeast(0) } ?: 0; since = null
            emit("level_pause"); Analytics.checkpoint(if(generation == Analytics.generation) snapshot("level_interrupted") else null)
        }
    }
    fun motion(dt: Float) {
        if (!active) return
        driveMs += dt * 1000.0
        hintsUsed = hintsUsed || session.hints; slowUsed = slowUsed || session.slow
        if (!moved) { moved = true; emit("level_move") }
    }
    fun incident(boundary: Boolean) {
        if (!active || generation != Analytics.generation) return
        if (boundary) boundaries++
        val event = snapshot("driving_incident")
        Analytics.emit(event.copy(strings = event.strings + ("incident" to if(boundary) "boundary" else if(session.impact?.car == true) "car" else "obstacle")))
    }
    fun action(action: String) {
        if (action == "rewind") rewinds++
        if (action == "hints_open") hintOpens++
        hintsUsed = hintsUsed || session.hints; slowUsed = slowUsed || session.slow
        // No steering/pedal/frame stream: meaningful actions and attempt summaries only.
        Analytics.emit(AnalyticsEvent("driving_action", context.strings + mapOf("action" to action, "attempt_id" to attemptId, "entry_point" to entryPoint), context.integers + ("attempt" to attempt)))
    }
    fun firstAction(action: String) { if (firstActions.add(action)) this.action(action) }
    fun demoStart() { end("demonstration"); demoUsed = true; action("demo_start") }
    fun dispose() { end("exit") }
}
