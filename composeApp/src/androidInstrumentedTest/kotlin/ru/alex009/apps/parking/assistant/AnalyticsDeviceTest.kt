package ru.alex009.apps.parking.assistant

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class AnalyticsDeviceTest {
    @Test fun realUiEventsReachTheNativeAdapterAndOptOutPersists() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("parking_coach", 0)
        prefs.edit().putString("progress", LearningProgress().encode()).putString("analyticsEnabled", "true")
            .remove("customLibrary").remove("customDraftId").putString("customDraft", ParkingDraft.preset(0).encode()).commit()
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .putExtra("language", "en").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        val recorded = CopyOnWriteArrayList<AnalyticsEvent>()
        val native = FirebaseAnalyticsSink()
        instrumentation.runOnMainSync {
            Analytics.bootstrap(object : AnalyticsSink {
                override fun configure(enabled: Boolean) = native.configure(enabled)
                override fun log(name: String, strings: Map<String, String>, integers: Map<String, Long>) {
                    recorded += AnalyticsEvent(name, strings, integers); native.log(name, strings, integers)
                }
                override fun property(name: String, value: String) = native.property(name, value)
            })
            activity.setContent { App(startLanguage = "en") }
        }
        val ui = LinkTestUi(activity); ui.idle()
        ui.tap("Settings and language"); ui.tap("analytics-toggle")
        assertEquals("false", prefs.getString("analyticsEnabled", null)); assertFalse(Analytics.enabled)
        val count = recorded.size
        ui.tap("Done"); ui.tap("nav-progress"); ui.tap("Settings and language")
        assertEquals("Events leaked while opted out", count, recorded.size)
        ui.tap("analytics-toggle"); assertTrue(Analytics.enabled); assertEquals("true", prefs.getString("analyticsEnabled", null))
        ui.tap("Done"); ui.tap("nav-custom"); ui.tap("Save")
        ui.replaceText("parking-name", "PRIVATE_PARKING_NAME_12345"); ui.tap("Save")
        val id = ParkingLibrary.decode(prefs.getString("customLibrary", null)).entries.single().id
        ui.tap("Saved parkings"); ui.tap("saved-share-$id"); ui.tap("Copy link"); ui.tap("Done"); ui.tap("Back to editor")
        assertTrue(recorded.any { it.name == "saved_parking" && it.strings["action"] == "create" })
        assertTrue(recorded.any { it.name == "share" && it.strings["method"] == "clipboard" })
        assertTrue(recorded.any { it.name == "screen_view" && it.strings["screen_name"] == "parking_editor" })
        lateinit var session: DriveSession
        instrumentation.runOnMainSync {
            session = DriveSession(lessons()[0], true)
            session.analytics = DrivingAnalytics(session, "journey").also { it.start() }
            session.direction = -1; repeat(180) { session.tick(.03f) {} }; session.direction = 0; session.tick(.02f) {}
            assertTrue(session.complete)
            activity.setContent { ParkingResultDialog(session, Copy("en"), {}, {}) }
        }
        ui.idle(); ui.tap("result-share")
        val deadline = android.os.SystemClock.elapsedRealtime() + 10000
        while (recorded.none { it.name == "share" && it.strings["content_type"] == "result_image" } && android.os.SystemClock.elapsedRealtime() < deadline) {
            android.os.SystemClock.sleep(100)
        }
        assertEquals(1, recorded.count { it.name == "level_end" && it.strings["outcome"] == "completed" })
        assertTrue(recorded.any { it.name == "share" && it.strings["content_type"] == "result_image" })
        recorded.forEach {
            assertFalse(it.toString().contains("PRIVATE_PARKING_NAME")); assertFalse(it.toString().contains("parkingcoach://"))
            assertTrue(it.strings.size + it.integers.size <= 25)
        }
        context.cacheDir.resolve("analytics-events.txt").writeText(recorded.joinToString("\n"))
    }
}
