package ru.alex009.apps.parking.assistant

import kotlin.math.*
import kotlin.test.*

class CityMapTests {
    @Test fun cityIsStableAcrossRelaunchesAndHasTenDifferentFirstDistricts() {
        assertEquals(10,(0 until 10).map { generateCityDistrict(it).theme }.toSet().size)
        for(chapter in listOf(0,1,9,10,99,999)) assertEquals(generateCityDistrict(chapter),generateCityDistrict(chapter))
        assertNotEquals(generateCityDistrict(0).stops,generateCityDistrict(10).stops)
        assertNotEquals(generateCityDistrict(0).buildings,generateCityDistrict(10).buildings)
    }
    @Test fun aThousandDistrictsHaveReachableStopsAndScenery() {
        repeat(1000) { chapter ->
            val d=generateCityDistrict(chapter)
            assertEquals(10,d.stops.size)
            assertTrue(d.buildings.size>=8,"Sparse district $chapter: ${d.buildings.size}")
            assertTrue(d.trees.size>=3,"Treeless district $chapter")
            d.stops.forEachIndexed { index,stop ->
                // The smallest supported map is 280 dp wide; targets are always 56 dp.
                val center=stop.parking.x*280f/CITY_WIDTH
                assertTrue(center in 28f..252f,"Clipped stop $chapter/$index")
                assertEquals(stop.road,d.roadPosition(index+1f))
                if(index>0) assertTrue((stop.parking.y-d.stops[index-1].parking.y)*280f/CITY_WIDTH>=56f)
            }
            assertEquals(CityPoint(180f,0f),d.roadPosition(-1f))
            assertEquals(CityPoint(180f,CITY_HEIGHT),d.roadPosition(12f))
            for(t in 0..110) {
                val p=d.roadPosition(t/10f)
                assertTrue(p.x in 0f..CITY_WIDTH && p.y in 0f..CITY_HEIGHT)
            }
            d.streetCars.forEachIndexed { i, car ->
                assertFalse(d.streetCars.take(i).any { abs(it.y-car.y)<12 && abs(it.x-car.x)<23 },"Overlapping city cars $chapter")
            }
            d.buildings.forEach { b ->
                d.stops.forEach { stop ->
                    val touch=CityRect(stop.parking.x-28,stop.parking.y-28,56f,56f)
                    assertFalse(b.visualBounds.intersects(touch),"Building hides stop $chapter")
                }
            }
        }
    }
    @Test fun cityTravelDoesNotChangeStoredLessonIdentityOrRevealAnotherBatchEarly() {
        var progress=LearningProgress()
        repeat(9) { progress=progress.record(campaignLesson(it),2,"2026-11-25") }
        assertEquals(0,progress.chapter)
        val oldIds=progress.best.keys.toSet()
        repeat(100) {generateCityDistrict(it)}
        assertEquals(oldIds,progress.best.keys)
        progress=progress.record(campaignLesson(9),3,"2026-11-25")
        assertEquals(1,progress.chapter)
        assertEquals(10,progress.nextRoute)
        assertEquals(progress,LearningProgress.decode(progress.encode()))
    }
}
