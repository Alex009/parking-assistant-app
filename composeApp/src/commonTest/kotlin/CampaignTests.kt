package ru.alex009.apps.parking.assistant

import kotlin.test.*

class CampaignTests {
    @Test fun aThousandDistinctLevelsHaveSafeReferenceSolutions() {
        val signatures = mutableSetOf<String>()
        repeat(1000) { index ->
            val l = campaignLesson(index)
            assertEquals(l.en, campaignLessonTitle(index, Copy("en")), "English map title $index")
            assertEquals(l.ru, campaignLessonTitle(index, Copy("ru")), "Russian map title $index")
            l.route.forEachIndexed { i, p ->
                assertFalse(l.contact(p.pose), "level $index contact at $i")
                assertTrue(l.inBounds(p.pose), "level $index out of bounds at $i")
            }
            assertTrue(l.goal.contains(l.route.last().pose), "level $index misses target")
            assertFalse(l.goal.contains(l.initial), "level $index starts complete")
            signatures += "${l.initial}:${l.goal}:${l.barriers}"
        }
        assertEquals(1000, signatures.size)
    }
    @Test fun guidedControlsCanCompleteTheFirstBlockIncludingNarrowTargets() {
        repeat(10) { index ->
            val l=campaignLesson(index);val s=DriveSession(l,true)
            l.steps.forEach { step ->
                s.steering=step.steering;s.direction=if(step.distance<0)-1 else 1
                var left=kotlin.math.abs(step.distance)
                while(left>.00001f && s.direction!=0) {
                    val distance=kotlin.math.min(left,.0095f);s.tick(distance/.95f) { }
                    left-=distance
                }
            }
            s.direction=0;s.tick(.02f) { }
            assertTrue(s.complete,"guided level $index misses target: ${s.pose}")
        }
    }
    @Test fun chapterUnlocksOnlyAfterAllTenAndOldHistoryIsRetained() {
        var p = LearningProgress()
        repeat(9) { p = p.record(campaignLesson(it), 2, "2026-11-25"); assertEquals(0, p.chapter) }
        p = p.record(campaignLesson(9), 3, "2026-11-25")
        assertEquals(1, p.chapter); assertEquals(10, p.nextRoute); assertEquals(10, p.routeCompleted)
        val xp = p.xp; p = p.record(campaignLesson(9), 1, "2026-11-25"); assertEquals(xp, p.xp)
        assertEquals(p, LearningProgress.decode(p.encode()))
    }
    @Test fun oldProgressMigratesWithoutLoss() {
        val p = LearningProgress.decode("1|3|parallel|2026-11-25|parallel:2")
        assertEquals(3, p.practices); assertEquals(3, p.best["parallel"]); assertEquals(0, p.chapter)
    }
    @Test fun onlyLegacyAssistedScoresAreUpgradedAndCurrentTwoStarScoresPersist() {
        val migrated = LearningProgress.decode("2|7|parallel|2026-11-25|first-move:1,parallel:2,reverse-bay:3|2")
        assertEquals(mapOf("first-move" to 1, "parallel" to 3, "reverse-bay" to 3), migrated.best)
        assertEquals(7, migrated.practices); assertEquals(2, migrated.celebratedChapter)
        assertEquals(setOf("2026-11-25"), migrated.days); assertEquals("parallel", migrated.lastLesson)
        assertEquals(migrated, LearningProgress.decode(migrated.encode()))
        val current = LearningProgress().record(lessons()[0], 2, "2026-11-25")
        assertEquals(current, LearningProgress.decode(current.encode()))
        val improved = current.record(lessons()[0], 3, "2026-11-26").record(lessons()[0], 2, "2026-11-26")
        assertEquals(3, improved.best["first-move"])
    }
    @Test fun customDimensionsAndRotatedObstaclesAffectGeometry() {
        val d = ParkingDraft.preset(0)
        assertEquals(d, ParkingDraft.decode(d.encode()))
        assertNull(ParkingDraft.decode("1|NaN,1,2,3,4|||"))
        assertFalse(overlaps(Barrier(0f,0f,1f,5f,angle = radians(90f)).polygon, Barrier(.2f,-2f,.2f,.2f).polygon))
    }
}
