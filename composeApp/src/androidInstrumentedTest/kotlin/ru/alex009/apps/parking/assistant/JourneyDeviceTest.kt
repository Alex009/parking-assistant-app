package ru.alex009.apps.parking.assistant

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*
import kotlin.math.*

@RunWith(AndroidJUnit4::class)
class JourneyDeviceTest {
    @Test fun completeAChapterUsingTheActualMotionModelAndPersistIt() {
        var progress=LearningProgress()
        val chapters=(InstrumentationRegistry.getArguments().getString("cityChapters") ?: "1").toInt().coerceIn(1,10)
        repeat(chapters*10) { index ->
            val level=campaignLesson(index); val s=DriveSession(level,false)
            for(step in level.steps) {
                s.steering=step.steering; s.direction=if(step.distance<0)-1 else 1
                var remaining=abs(step.distance)
                while(remaining>.00001f) {
                    val distance=min(remaining,.95f*.02f)
                    s.tick(distance/.95f) { }
                    assertFalse("level $index contact",s.contact); assertFalse(s.boundary)
                    remaining-=distance
                }
            }
            s.direction=0; var awards=0
            s.tick(.02f) { stars -> progress=progress.record(level,stars,"2026-11-25"); awards++ }
            assertTrue("level $index incomplete",s.complete); assertEquals(1,awards)
        }
        assertEquals(chapters,progress.chapter); assertEquals(chapters*10,progress.routeCompleted)
        val prefs=InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("parking_coach",Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putString("progress",progress.encode()).commit())
        val loaded=LearningProgress.decode(prefs.getString("progress",null))
        assertEquals(progress,loaded); assertTrue(loaded.chapter>loaded.celebratedChapter)
    }
}
