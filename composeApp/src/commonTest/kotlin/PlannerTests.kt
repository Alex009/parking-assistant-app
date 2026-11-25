package ru.alex009.apps.parking.assistant

import kotlin.coroutines.*
import kotlin.test.*

private fun <T> synchronousCoroutine(block: suspend () -> T): T {
    var outcome: Result<T>?=null
    block.startCoroutine(object: Continuation<T> { override val context=EmptyCoroutineContext
        override fun resumeWith(result:Result<T>) { outcome=result } })
    return checkNotNull(outcome).getOrThrow()
}
class PlannerTests {
    @Test fun commonLayoutsHaveCollisionFreePlansForActualVehicle() {
        repeat(3) { preset ->
            val d=ParkingDraft.preset(preset)
            val result=synchronousCoroutine { planParking(d,maxSeconds=15f) }
            assertTrue(result is PlanResult.Found,"preset $preset: $result")
            val l=d.lesson(result.steps)
            assertTrue(l.goal.contains(l.route.last().pose))
            l.route.forEach { assertFalse(l.contact(it.pose),"preset $preset") }
        }
    }
    @Test fun movingTheStartAndChangingVehicleAreHandledWithoutAStaleRoute() {
        val base=ParkingDraft.preset(0)
        val cases=listOf(base.copy(initial=advance(base.initial,.5f,0f)),
            base.copy(vehicle=base.vehicle.copy(width=1.95f,maxHandwheelAngle=450f)))
        for(d in cases) {
            val result=synchronousCoroutine {planParking(d,maxSeconds=15f)}
            assertTrue(result is PlanResult.Found)
            val l=d.lesson(result.steps)
            assertTrue(l.goal.contains(l.route.last().pose));l.route.forEach {assertFalse(l.contact(it.pose))}
            assertEquals(d,ParkingDraft.decode(d.encode()))
        }
    }
    @Test fun anOverlappingStartIsRejectedWithoutClaimingImpossibility() {
        val d=ParkingDraft.preset(0); val p=d.initial.local(0f,1f)
        val bad=d.copy(barriers=d.barriers+Barrier(p.x-.5f,p.y-.5f,1f,1f))
        assertEquals(PlanResult.NotFound(0),synchronousCoroutine {planParking(bad)})
    }
    @Test fun boundsAndWheelDragAreConsistentAcrossZoomAndTheAngleSeam() {
        val l=campaignLesson(30); val t=mapTransform(l,360f,300f,MapCamera.fit(l).copy(zoom=2f))
        val p=Point(1.3f,-2.4f);val screen=t.screen(p);val back=t.world(screen.x,screen.y)
        assertEquals(p.x,back.x,.0001f);assertEquals(p.y,back.y,.0001f)
        assertTrue(kotlin.math.abs(wheelDragDelta(Point(-100f,1f),Point(-100f,-1f),0f,0f))<2f)
    }
}
