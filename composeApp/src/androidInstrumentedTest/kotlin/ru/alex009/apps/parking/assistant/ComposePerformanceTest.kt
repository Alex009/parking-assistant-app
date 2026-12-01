package ru.alex009.apps.parking.assistant

import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Deterministic regression checks complement the separate release Macrobenchmarks. */
@RunWith(AndroidJUnit4::class)
class ComposePerformanceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test @SdkSuppress(minSdkVersion = 26)
    fun motionRedrawsTheCarWithoutRecomposingTheScene() {
        val lesson = lessons()[0]
        val session = DriveSession(lesson, true)
        ui.runOnUiThread {
            ui.activity.setContent { MaterialTheme {
                MapPanel(lesson, session, localizedCopy("en"), Modifier.fillMaxSize(), {}) {}
            } }
        }
        ui.waitForIdle()
        val before = ui.onNodeWithTag("parking-scene").captureToImage().toPixelMap()
        val recomposers = Recomposer.runningRecomposers.value.toList()
        val compositionsBefore = recomposers.sumOf { it.changeCount }
        repeat(60) {
            ui.runOnIdle { session.pose = session.pose.copy(y = session.pose.y + .025f) }
            ui.waitForIdle()
        }
        val compositions = recomposers.sumOf { it.changeCount } - compositionsBefore
        val after = ui.onNodeWithTag("parking-scene").captureToImage().toPixelMap()
        var changed = 0
        for (y in 0 until before.height step 4) for (x in 0 until before.width step 4) {
            if (before[x, y] != after[x, y]) changed++
        }
        assertTrue("Actual car pixels must move", changed > 30)
        val report = "{\"poseUpdates\":60,\"compositionChanges\":$compositions,\"changedPixelSamples\":$changed}"
        ui.activity.cacheDir.resolve("compose-performance.json").writeText(report)
        val limit = InstrumentationRegistry.getArguments().getString("sceneCompositionBudget")?.toLong() ?: 2L
        assertTrue("60 pose updates caused $compositions composition changes (budget $limit)", compositions <= limit)
    }

    @Test fun pedalsSteeringAndCancellationUseRealInputAndMotion() {
        val session = DriveSession(lessons()[0], false)
        ui.runOnUiThread {
            ui.activity.setContent { MaterialTheme { DrivingControls(session, localizedCopy("en")) } }
        }
        ui.onNodeWithTag("pedal-go").performTouchInput { down(center) }
        ui.runOnIdle {
            assertEquals(-1, session.direction)
            repeat(30) { session.tick(.02f) {} }
            assertTrue(session.distance > .4f)
            assertFalse(session.contact)
        }
        ui.onNodeWithTag("pedal-go").performTouchInput { up() }
        ui.runOnIdle { assertEquals(0, session.direction) }
        ui.onNodeWithTag("steering-wheel").performTouchInput {
            down(Offset(center.x, height * .12f))
            repeat(12) { index ->
                val angle = (index + 1) * kotlin.math.PI.toFloat() / 24
                moveTo(Offset(center.x + width * .38f * kotlin.math.sin(angle),
                    center.y - height * .38f * kotlin.math.cos(angle)), 20)
            }
            up()
        }
        ui.runOnIdle { assertTrue("Rim drag must steer", session.steering > .1f) }
        ui.onNodeWithTag("pedal-go").performTouchInput { down(center); cancel() }
        ui.runOnIdle { assertEquals("Cancelled touch must stop the car", 0, session.direction) }
        ui.onNodeWithTag("pedal-stop").performTouchInput { down(center) }
        ui.runOnIdle { assertTrue(session.braking) }
        ui.onNodeWithTag("pedal-stop").performTouchInput { up() }
        ui.runOnIdle { assertFalse(session.braking) }
    }

    @Test @SdkSuppress(minSdkVersion = 26)
    fun cachedSceneMatchesExportRendererAfterStateAndCameraChanges() {
        val lesson = parallelLesson()
        val session = DriveSession(lesson, true)
        var camera by mutableStateOf(MapCamera.fit(lesson))
        var editorRenderer by mutableStateOf(false)
        ui.runOnUiThread {
            ui.activity.setContent { MaterialTheme { Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().testTag("cached")) {
                    if (editorRenderer) ParkingMap(lesson, session.pose, session.steering, session.hints,
                        session.trail, session.contact, modifier = Modifier.fillMaxSize(), cameraProvider = { camera })
                    else DrivingMap(lesson, session, session.hints, { camera }, Modifier.fillMaxSize(), "")
                }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().testTag("reference")) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawParkingMap(lesson, session.pose, session.steering, session.hints, session.trail,
                            session.contact, impact = session.impact?.point, camera = camera)
                    }
                }
            } } }
        }
        repeat(12) { state ->
            ui.runOnIdle {
                editorRenderer = state >= 5
                val position = state % 5
                session.pose = advance(lesson.initial, -position * .35f, .4f)
                session.steering = if (state % 2 == 0) .4f else -.6f
                session.trail = listOf(lesson.initial, session.pose)
                session.contact = state == 3
                session.hints = position != 4
                camera = MapCamera.fit(lesson).copy(x = position * .7f, zoom = 1f + position * .25f)
                if (state == 10) {
                    // A moved editor object may be outside the initial fit bounds.
                    session.pose = Pose(35f, -20f)
                    camera = MapCamera(35f, -20f, 1.3f)
                }
            }
            ui.waitForIdle()
            val cachedImage = ui.onNodeWithTag("cached").captureToImage()
            val referenceImage = ui.onNodeWithTag("reference").captureToImage()
            val cached = cachedImage.toPixelMap()
            val reference = referenceImage.toPixelMap()
            assertEquals(reference.width, cached.width); assertEquals(reference.height, cached.height)
            var different = 0; var total = 0
            for (y in 0 until cached.height step 2) for (x in 0 until cached.width step 2) {
                val a = cached[x, y]; val b = reference[x, y]
                if (kotlin.math.abs(a.red - b.red) + kotlin.math.abs(a.green - b.green) + kotlin.math.abs(a.blue - b.blue) > .12f) different++
                total++
            }
            if (different.toFloat() / total >= .01f) {
                for ((name, image) in listOf("cached" to cachedImage, "reference" to referenceImage)) {
                    ui.activity.cacheDir.resolve("scene-$state-$name.png").outputStream().use {
                        image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
            assertTrue("Cached state $state differs from export renderer: $different/$total", different.toFloat() / total < .01f)
        }
    }

    @Test @SdkSuppress(minSdkVersion = 26)
    fun editorCameraGesturesDoNotRecomposeTheTools() {
        ui.runOnUiThread {
            writePreference("customDraft", ParkingDraft.preset(0).encode())
            writePreference("customDraftId", "")
            ui.activity.setContent { MaterialTheme { SituationEditor(localizedCopy("en")) { _, _ -> } } }
        }
        ui.waitForIdle()
        val recomposers = Recomposer.runningRecomposers.value.toList()
        val before = recomposers.sumOf { it.changeCount }
        ui.onNodeWithTag("parking-scene").performTouchInput {
            swipe(Offset(width * .03f, height * .03f), Offset(width * .15f, height * .15f), 500)
        }
        ui.onNodeWithContentDescription("Zoom in").performClick()
        ui.onNodeWithContentDescription("Zoom out").performClick()
        ui.waitForIdle()
        val changes = recomposers.sumOf { it.changeCount } - before
        ui.activity.cacheDir.resolve("editor-performance.json").writeText("{\"cameraCompositionChanges\":$changes}")
        assertTrue("Camera gestures recomposed editor tools $changes times", changes <= 2)
        ui.onNodeWithContentDescription("Fit layout").performClick()
    }
}
