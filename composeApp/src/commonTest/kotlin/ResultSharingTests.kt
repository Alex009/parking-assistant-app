package ru.alex009.apps.parking.assistant

import kotlin.test.*

class ResultSharingTests {
    private fun finished(contacts: Int = 0): DriveSession {
        val s = DriveSession(lessons()[0], true); s.hits = contacts; s.direction = -1
        repeat(180) { s.tick(.03f) { } }; s.direction = 0; s.tick(.02f) { }
        assertTrue(s.complete); return s
    }
    @Test fun sharingFreezesTheEarnedResultAndActualPathBeforeRetry() {
        val s = finished(1); val result = s.resultSnapshot()
        assertEquals(2, result.stars); assertEquals(1, result.contacts)
        assertEquals(s.pose, result.pose); assertEquals(s.pose, result.trail.last())
        assertEquals(s.lesson.initial, result.trail.first()); assertTrue(result.trail.size > 2)
        assertEquals(s.distance, result.distance)
        s.reset()
        assertEquals(2, result.stars); assertEquals(1, result.contacts)
        assertTrue(result.lesson.goal.contains(result.pose)); assertTrue(result.distance > .5f)
        assertNotEquals(s.pose, result.pose)
    }
    @Test fun aDemonstrationOrUnfinishedAttemptCannotBeSharedAsSuccess() {
        val s = DriveSession(lessons()[0], true)
        assertFailsWith<IllegalArgumentException> { s.resultSnapshot() }
        s.demo(); repeat(1000) { s.tick(.03f) { } }
        assertTrue(s.lesson.goal.contains(s.pose)); assertFalse(s.complete)
        assertFailsWith<IllegalArgumentException> { s.resultSnapshot() }
    }
    @Test fun downloadLinkAndScoreAreIncludedInBothLanguages() {
        val result = finished().resultSnapshot()
        for (copy in listOf(Copy("ru"), Copy("en"))) {
            val text = result.caption(copy)
            assertTrue(text.contains(APP_DOWNLOAD_URL)); assertTrue(text.contains(copy.title(result.lesson)))
            assertTrue(text.contains(if(copy.ru) "3 из 3" else "3/3"))
        }
        assertEquals("https://play.google.com/store/apps/details?id=dev.icerock.parking.assistant", APP_DOWNLOAD_URL)
    }
    @Test fun theImageFitsTheActualDrivenPathIncludingDetours() {
        val result = finished().resultSnapshot().copy(trail = listOf(Pose(-30f, -20f), Pose(25f, 35f)))
        val scene = result.scene()
        for (pose in result.trail + result.pose + result.lesson.initial) for (point in footprint(pose, result.lesson.vehicle)) {
            assertTrue(point.x > scene.minX && point.x < scene.maxX)
            assertTrue(point.y > scene.minY && point.y < scene.maxY)
        }
        assertEquals(result.lesson.barriers, scene.barriers); assertEquals(result.lesson.goal, scene.goal)
    }
}
