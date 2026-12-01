package dev.icerock.parking.benchmark

import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.*
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PACKAGE = "dev.icerock.parking.assistant.benchmark"
private const val ACTIVITY_PACKAGE = "ru.alex009.apps.parking.assistant"

/** Real gestures against the release UI, outside its process. No test clock or mock renderer. */
@RunWith(AndroidJUnit4::class)
class ParkingBenchmarks {
    @get:Rule val benchmark = MacrobenchmarkRule()
    private val iterations get() = InstrumentationRegistry.getArguments().getString("iterations")?.toInt() ?: 5
    private var originalIdleTimeout = 0L
    @Before fun queryAnimatedUiWithoutWaitingForTheAnimationToFinish() {
        originalIdleTimeout = Configurator.getInstance().waitForIdleTimeout
        Configurator.getInstance().waitForIdleTimeout = 0
    }
    @After fun restoreAutomationConfiguration() {
        Configurator.getInstance().waitForIdleTimeout = originalIdleTimeout
    }

    @Test fun coldStartup() = benchmark.measureRepeated(
        packageName = PACKAGE, metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Full(), startupMode = StartupMode.COLD,
        iterations = iterations, setupBlock = { pressHome() }
    ) {
        startActivityAndWait(Intent().setComponent(ComponentName(PACKAGE, "$ACTIVITY_PACKAGE.MainActivity")))
    }

    @Test fun journeyScroll() = frames("journey") {
        scrollScreen()
        assertNotNull(device.findObject(By.res("nav-learn")))
    }

    @Test fun atlasScroll() = frames("atlas", prepare = {
        node("open-city").click()
        check(device.wait(Until.hasObject(By.text("Your city")), 10_000))
    }) { scrollScreen(); assertNotNull(device.findObject(By.text("Your city"))) }

    @Test fun editorPanAndZoom() = frames("editor", prepare = {
        // Check the zoom actions before timing continuous panning at the same scale.
        checkNotNull(device.findObject(By.desc("Zoom in"))).click()
        checkNotNull(device.findObject(By.desc("Zoom out"))).click()
    }) {
        val scene = node("parking-scene").visibleBounds
        repeat(3) {
            device.swipe(scene.left + scene.width() / 5, scene.top + scene.height() / 5,
                scene.left + scene.width() / 3, scene.top + scene.height() / 3, 24)
            device.swipe(scene.left + scene.width() / 3, scene.top + scene.height() / 3,
                scene.left + scene.width() / 5, scene.top + scene.height() / 5, 24)
        }
        assertNotNull(device.findObject(By.res("nav-custom")))
    }

    @Test fun drivingWithGuidance() = frames("driving") {
        val pedal = node("pedal-go").visibleBounds
        // A stationary swipe is a held pedal, including normal pointer down/up handling.
        device.swipe(pedal.centerX(), pedal.centerY(), pedal.centerX(), pedal.centerY(), 180)
        val wheel = node("steering-wheel").visibleBounds
        device.swipe(wheel.centerX(), wheel.top + wheel.height() / 6,
            wheel.right - wheel.width() / 6, wheel.centerY(), 36)
        assertNotNull(device.findObject(By.res("parking-scene")))
    }

    @Test fun demonstration() {
        lateinit var start: android.graphics.Point
        frames("driving", prepare = {
            node("driving-options").click()
            start = checkNotNull(device.wait(Until.findObject(By.text("Show maneuver")), 10_000)).visibleCenter
        }) {
            // Inject directly: UiObject2's implicit idle synchronization can wait
            // for the whole demonstration instead of measuring its animation.
            device.click(start.x, start.y)
            SystemClock.sleep(150)
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val before = checkNotNull(automation.takeScreenshot())
            SystemClock.sleep(3500)
            val after = checkNotNull(automation.takeScreenshot())
            // Legacy accessibility bridges can report range.current == 0 even
            // while the slider and car visibly move. Check actual scene pixels.
            var changed = 0
            for (y in before.height / 10 until before.height * 3 / 5 step 8) {
                for (x in 0 until before.width step 8) if (before.getPixel(x, y) != after.getPixel(x, y)) changed++
            }
            InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply {
                putInt("demoChangedPixelSamples", changed)
            })
            before.recycle(); after.recycle()
            assertTrue("The measured demonstration must move actual scene pixels: $changed", changed > 25)
        }
    }

    private fun frames(scenario: String, prepare: MacrobenchmarkScope.() -> Unit = {},
        journey: MacrobenchmarkScope.() -> Unit) = benchmark.measureRepeated(
        packageName = PACKAGE, metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Full(), iterations = iterations,
        setupBlock = {
            killProcess()
            startActivityAndWait(Intent().setComponent(ComponentName(PACKAGE, "$ACTIVITY_PACKAGE.BenchmarkActivity"))
                .putExtra("scenario", scenario))
            node(if (scenario == "driving") "steering-wheel" else "nav-learn")
            prepare()
            SystemClock.sleep(1500) // Let initial layout/menu/city-entry animations settle, outside timing.
        }, measureBlock = journey)
}

private fun MacrobenchmarkScope.node(tag: String): UiObject2 =
    checkNotNull(device.wait(Until.findObject(By.res(tag)), 10_000)) { "Missing UI node: $tag" }

private fun MacrobenchmarkScope.scrollScreen() {
    val x = device.displayWidth / 2
    val top = device.displayHeight * 3 / 10
    val bottom = device.displayHeight * 7 / 10
    repeat(3) {
        device.swipe(x, bottom, x, top, 24)
        device.swipe(x, top, x, bottom, 24)
    }
}
