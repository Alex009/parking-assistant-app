package ru.alex009.apps.parking.assistant

import kotlin.math.*
import kotlin.test.*

class DrivingTests {
    @Test fun straightAndReverseAreReversible() {
        val start = Pose(1f, 2f, .7f)
        for (steering in listOf(-1f, -.3f, 0f, .3f, 1f)) {
            val back = advance(advance(start, 3f, steering), -3f, steering)
            assertEquals(start.x, back.x, .0001f); assertEquals(start.y, back.y, .0001f)
            assertEquals(0f, angleDifference(start.heading, back.heading), .0001f)
        }
    }
    @Test fun rearAxleFollowsMeasuredTurningCircle() {
        val car = trainingCar; val r = car.radius
        val p = advance(Pose(0f, 0f), r * PI.toFloat() / 2, 1f)
        assertEquals(r, p.x, .001f); assertEquals(-r, p.y, .001f)
        assertEquals(PI.toFloat() / 2, p.heading, .001f)
    }
    @Test fun allDemonstrationsAreSafeAndFinishInsideTarget() {
        val samples = lessons() + (1..31).map { dailyLesson("2026-12-${it.toString().padStart(2, '0')}") }
        samples.forEach { lesson ->
            lesson.route.forEachIndexed { index, p ->
                assertFalse(lesson.contact(p.pose), "${lesson.id}: contact at $index: ${p.pose}")
                assertTrue(lesson.inBounds(p.pose), "${lesson.id}: outside map at $index")
            }
            assertTrue(lesson.goal.contains(lesson.route.last().pose), "${lesson.id}: demonstration misses target")
            assertFalse(lesson.goal.contains(lesson.initial), "${lesson.id}: already complete at start")
        }
    }
    @Test fun collisionsIncludeRotatedCornersButNotSeparatedCars() {
        val car = footprint(Pose(0f, 0f, radians(45f)))
        assertTrue(overlaps(car, Barrier(1.4f, -2f, .3f, .3f).polygon))
        assertFalse(overlaps(car, Barrier(-5f, -5f, 1f, 1f).polygon))
    }
    @Test fun targetRequiresFullBodyAndCorrectHeading() {
        val goal = ParkingGoal(Pose(0f, 0f))
        assertTrue(goal.contains(Pose(0f, 0f)))
        assertFalse(goal.contains(Pose(1f, 0f)))
        assertFalse(goal.contains(Pose(0f, 0f, radians(20f))))
        assertFalse(goal.contains(Pose(0f, 2f)))
    }
    @Test fun progressRoundTripAndBestResultNeverRegresses() {
        val lesson = lessons()[0]
        val first = LearningProgress().record(lesson, 3, "2026-11-25")
        val again = first.record(lesson, 1, "2026-11-26")
        assertEquals(3, again.best[lesson.id]); assertEquals(1, again.completed)
        assertEquals(2, again.practices); assertEquals(again, LearningProgress.decode(again.encode()))
        assertEquals(LearningProgress(), LearningProgress.decode("invalid"))
        assertEquals(LearningProgress(), LearningProgress.decode("2|0|||"))
    }
}
