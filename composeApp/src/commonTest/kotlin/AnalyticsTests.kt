package ru.alex009.apps.parking.assistant

import kotlin.test.*

internal class RecordingAnalytics : AnalyticsSink {
    val events = mutableListOf<AnalyticsEvent>()
    val properties = mutableMapOf<String, String>()
    var collecting = true
    override fun configure(enabled: Boolean) { collecting = enabled }
    override fun log(name: String, strings: Map<String, String>, integers: Map<String, Long>) { events += AnalyticsEvent(name, strings, integers) }
    override fun property(name: String, value: String) { properties[name] = value }
}

class AnalyticsTests {
    private lateinit var sink: RecordingAnalytics
    @BeforeTest fun setup() { sink = RecordingAnalytics(); Analytics.install(sink, true) }
    @AfterTest fun finish() { Analytics.install(RecordingAnalytics(), false) }
    private fun tracked(): DriveSession = DriveSession(lessons()[0], true).also {
        it.analytics = DrivingAnalytics(it, "journey"); it.analytics!!.start()
    }
    private fun finish(s: DriveSession) {
        s.direction = -1; repeat(180) { s.tick(.03f) {} }; s.direction = 0; s.tick(.02f) {}
        assertTrue(s.complete)
    }
    @Test fun earnedCompletionIsLoggedOnceWithRealMetrics() {
        val s = tracked(); finish(s); repeat(10) { s.tick(.03f) {} }; s.analytics!!.dispose()
        assertEquals(1, sink.events.count { it.name == "level_start" })
        assertEquals(1, sink.events.count { it.name == "level_move" })
        val end = sink.events.single { it.name == "level_end" }
        assertEquals("completed", end.strings["outcome"]); assertEquals("true", end.strings["success"])
        assertEquals(3L, end.integers["stars"]); assertTrue(end.integers.getValue("distance_cm") > 50)
        assertEquals(0L, end.integers["contacts"]); assertEquals(1L, end.integers["hints_used"])
        assertTrue(sink.events.all { it.strings.size + it.integers.size <= 25 && it.integers["schema_version"] == 1L })
    }
    @Test fun restartsAndDemonstrationsAreDistinctFromSuccessfulAttempts() {
        val s = tracked(); s.nudge(-1); s.reset(); s.demo()
        repeat(1000) { s.tick(.03f) {} }
        assertFalse(s.complete)
        assertEquals(listOf("restart", "demonstration"), sink.events.filter { it.name == "level_end" }.map { it.strings["outcome"] })
        assertEquals(2, sink.events.count { it.name == "level_start" })
        s.reset(); finish(s)
        val last = sink.events.last { it.name == "level_end" }
        assertEquals("completed", last.strings["outcome"]); assertEquals(3L, last.integers["attempt"])
        assertEquals(1L, last.integers["demo_used"])
    }
    @Test fun elapsedTimeExcludesTheBackgroundAndDoublePauses() {
        val s = DriveSession(lessons()[0], false); var time = 0L
        val a = DrivingAnalytics(s, "progress") { time }; a.start()
        time = 2500; a.foreground(false); a.foreground(false)
        time = 90000; a.foreground(true); time += 1500; a.end("exit"); a.dispose()
        assertEquals(4000L, sink.events.single { it.name == "level_end" }.integers["elapsed_ms"])
        assertEquals(1, sink.events.count { it.name == "level_pause" }); assertEquals(1, sink.events.count { it.name == "level_resume" })
    }
    @Test fun optOutSuppressesEventsPropertiesAndTheOldAttemptAfterReEnabling() {
        val s = tracked(); Analytics.setEnabled(false); val count = sink.events.size
        assertFalse(sink.collecting); Analytics.feature("editor", "open"); Analytics.profile("ru", LearningProgress())
        assertEquals(count, sink.events.size); assertTrue(sink.properties.isEmpty())
        Analytics.setEnabled(true); s.analytics!!.end("exit")
        assertFalse(sink.events.any { it.name == "level_end" })
        s.reset(); finish(s); assertEquals(1, sink.events.count { it.name == "level_end" })
    }
    @Test fun customAndDailyContextsNeverContainUserContentOrChangingDates() {
        val draft = ParkingDraft.preset(0).lesson().copy(id = "custom-123456", en = "Private parking", ru = "Секретное место")
        val c = draft.analyticsContext()
        assertEquals("custom", c.strings["level_name"])
        assertFalse(c.toString().contains("123456")); assertFalse(c.toString().contains("Private"))
        assertEquals(dailyLesson("2026-11-30").analyticsContext(), dailyLesson("2026-12-01").analyticsContext())
        assertEquals(43L, campaignLesson(42).analyticsContext().integers["level_number"])
    }
    @Test fun interruptionCheckpointsAreVersionedAndRejectMalformedValues() {
        val event = AnalyticsEvent("level_interrupted", mapOf("level_type" to "campaign", "level_name" to "route_1"), mapOf("elapsed_ms" to 500L))
        assertEquals(event, PendingAttempt.decode(PendingAttempt.encode(event)))
        listOf("", "2|s:level_type:campaign", "1|s:level_type:campaign|s:x:https://private", "1|n:x:nan").forEach { assertNull(PendingAttempt.decode(it)) }
    }
    @Test fun screenRecompositionAndHighFrequencyControlsDoNotFloodEvents() {
        val parent = Any(); val child = Any()
        Analytics.enterScreen(parent, "driving"); Analytics.enterScreen(child, "step_hints"); Analytics.leaveScreen(child); Analytics.leaveScreen(parent)
        assertEquals(listOf("driving", "step_hints", "driving"), sink.events.filter { it.name == "screen_view" }.map { it.strings["screen_name"] })
        val s = tracked(); repeat(100) { s.analytics!!.firstAction("steer") }
        assertEquals(1, sink.events.count { it.name == "driving_action" })
    }
    @Test fun anUnavailableAnalyticsBackendCannotBreakDriving() {
        Analytics.install(object : AnalyticsSink {
            override fun configure(enabled: Boolean) { error("unavailable") }
            override fun log(name: String, strings: Map<String, String>, integers: Map<String, Long>) { error("unavailable") }
            override fun property(name: String, value: String) { error("unavailable") }
        }, true)
        finish(tracked())
    }
}
