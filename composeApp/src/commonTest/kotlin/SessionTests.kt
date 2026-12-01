package ru.alex009.apps.parking.assistant

import kotlin.test.*
import kotlin.math.*

class SessionTests {
    @Test fun demonstrationCannotEarnProgress() {
        val s = DriveSession(lessons()[1], true); var awards = 0
        s.demo(); repeat(1000) { s.tick(.03f) { awards++ } }
        assertFalse(s.demoPlaying); assertTrue(s.demonstration)
        assertTrue(s.lesson.goal.contains(s.pose)); assertFalse(s.complete); assertEquals(0, awards)
        s.reset(); assertEquals(s.lesson.initial, s.pose); assertFalse(s.demonstration)
    }
    @Test fun finishingAwardsOnlyOnceAndRequiresReleasingControls() {
        val s = DriveSession(lessons()[0], false); var awards = 0
        s.direction = -1
        repeat(180) { s.tick(.03f) { awards++ } }
        assertTrue(s.lesson.goal.contains(s.pose)); assertEquals(0, awards)
        s.direction = 0; repeat(20) { s.tick(.03f) { awards++ } }
        assertEquals(1, awards); assertEquals(3, s.stars)
    }
    @Test fun rewindRecoversFromCollisionWithoutErasingContactCount() {
        val s = DriveSession(lessons()[0], false)
        s.pose = Pose(3f, -1.7f); s.direction = -1
        s.tick(.03f) { fail("Cannot complete after contact") }
        assertTrue(s.contact); assertEquals(1, s.hits)
        s.undo(); assertFalse(s.contact); assertEquals(1, s.hits); assertEquals(s.lesson.initial, s.pose)
    }
    @Test fun guidedTurningPointStopsBeforeNextSteeringAction() {
        val s = DriveSession(lessons()[1], true)
        s.steering = 1f; s.direction = -1
        repeat(200) { s.tick(.02f) { } }
        assertEquals(0, s.direction); assertEquals(1, s.guidedStage); assertTrue(s.checkpoint)
        assertFalse(s.contact); assertFalse(s.complete)
        s.steering = -1f; s.direction = -1
        repeat(150) { s.tick(.02f) { } }
        s.direction = 0; s.tick(.02f) { }
        assertTrue(s.complete); assertEquals(3, s.stars)
    }
    @Test fun contactRatingSurvivesRewindButRestartAllowsAFullScore() {
        for (contacts in 1..3) {
            val s = DriveSession(lessons()[0], true)
            repeat(contacts) {
                s.pose = Pose(3f, -1.7f); s.direction = -1
                s.tick(.03f) { fail("Cannot complete after contact") }
                assertTrue(s.contact)
                s.undo()
            }
            assertEquals(contacts, s.hits)
            s.direction = -1; repeat(180) { s.tick(.03f) { } }
            s.direction = 0; var awarded = 0; s.tick(.02f) { awarded = it }
            assertTrue(s.complete); assertEquals(if (contacts == 1) 2 else 1, awarded)
            s.reset(); assertTrue(s.hints)
            s.direction = -1; repeat(180) { s.tick(.03f) { } }
            s.direction = 0; s.tick(.02f) { awarded = it }
            assertTrue(s.complete); assertEquals(3, awarded)
        }
    }
    @Test fun enablingGuidanceAndPrecisionPaceStillAllowsThreeStars() {
        val s = DriveSession(lessons()[0], false)
        s.hints = true; s.slow = true; s.direction = -1
        repeat(360) { s.tick(.03f) { } }
        s.direction = 0; s.tick(.02f) { }
        assertTrue(s.complete); assertEquals(0, s.hits); assertEquals(3, s.stars)
    }
    @Test fun dailyExerciseIsStableWithinDayButChangesNextDay() {
        val a = dailyLesson("2026-11-25"); val b = dailyLesson("2026-11-25"); val c = dailyLesson("2026-11-26")
        assertEquals(a.initial, b.initial); assertEquals(a.steps, b.steps)
        assertNotEquals(a.initial, c.initial)
    }
}
