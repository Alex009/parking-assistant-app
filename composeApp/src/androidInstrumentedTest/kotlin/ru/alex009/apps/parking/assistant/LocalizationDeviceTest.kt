package ru.alex009.apps.parking.assistant

import androidx.activity.compose.setContent
import androidx.compose.material.MaterialTheme
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.Intent
import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LocalizationDeviceTest {
    @Test fun allNativeResourcesFormatAndTheAppFollowsSystemConfiguration() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        appContext = context.applicationContext
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val config = android.app.LocaleConfig(context)
            assertEquals(android.app.LocaleConfig.STATUS_SUCCESS, config.status)
            val advertised = config.supportedLocales!!
            assertEquals(SUPPORTED_LANGUAGES, (0 until advertised.size()).map { supportedLanguage(advertised[it].toLanguageTag()) }.toSet())
        }
        val learn = mapOf("en" to "Learn", "ru" to "Уроки", "es" to "Aprender", "fr" to "Apprendre", "de" to "Lernen", "pt" to "Aprender",
            "zh" to "学习", "ja" to "学ぶ", "ko" to "학습", "hi" to "सीखें", "ar" to "تعلّم", "id" to "Belajar")
        val rendered = mutableListOf<String>()
        for (language in SUPPORTED_LANGUAGES) {
            val copy = localizedCopy(language)
            assertEquals(language, copy.language); assertEquals(learn[language], copy.t(TextKey.learn))
            assertEquals(language == "ar", copy.rtl)
            for (key in TextKey.entries) {
                val value = copy.t(key, "1", "2", "3", "4", "5", "6")
                assertFalse("$language/$key is blank", value.isBlank())
                assertFalse("$language/$key has unformatted arguments: $value", Regex("%\\d+\\$[s@d]").containsMatchIn(value))
            }
            for (key in QuantityKey.entries) for (count in listOf(0, 1, 2, 3, 5, 11, 101, 1_000_000)) {
                val value = copy.q(key, count, count, count, count, count, count)
                assertFalse(value.isBlank()); assertFalse(Regex("%\\d+\\$[s@d]").containsMatchIn(value))
            }
            for (lesson in lessons()) {
                assertFalse(copy.title(lesson).isBlank()); assertFalse(copy.detail(lesson).isBlank())
                lesson.steps.forEach { assertFalse(copy.step(it).isBlank()) }
            }
            val private = SavedParking(99, "PRIVATE HOME / عند البيت / 家", ParkingDraft.preset(0)).lesson()
            assertEquals("PRIVATE HOME / عند البيت / 家", copy.title(private))
            val s = DriveSession(lessons()[0], true); s.direction = -1
            repeat(180) { s.tick(.03f) {} }; s.direction = 0; s.tick(.02f) {}
            val caption = s.resultSnapshot().caption(copy)
            assertTrue(caption.contains(APP_DOWNLOAD_URL)); assertTrue(caption.contains(copy.title(s.lesson)))
            rendered += "$language: ${copy.t(TextKey.learn)} | ${copy.starReason(2)} | ${copy.n(1.5)}"
        }
        for(tag in listOf("es-MX", "pt-BR", "zh-Hans-CN", "in-ID")) assertEquals(learn[supportedLanguage(tag)], localizedCopy(tag).t(TextKey.learn))
        for(tag in listOf("tr-TR", "he-IL", "zz-ZZ")) { assertEquals("Learn", localizedCopy(tag).t(TextKey.learn)); assertFalse(localizedCopy(tag).rtl) }
        assertTrue(localizedCopy("ru").starReason(2).contains("касания")); assertTrue(localizedCopy("ru").starReason(5).contains("касаний"))
        assertTrue(localizedCopy("ar").starReason(1).contains("واحدة")); assertTrue(localizedCopy("ar").starReason(2).contains("ملامستان"))
        assertTrue(localizedCopy("de").n(1.5).contains(',')); assertTrue(localizedCopy("ar").n(3).contains('٣'))
        context.cacheDir.resolve("localization-native.txt").writeText(rendered.joinToString("\n"))

        // The legacy saved selector must not override the OS/native Activity configuration.
        context.getSharedPreferences("parking_coach", 0).edit().putString("language", "ru").putString("progress", LearningProgress().encode()).commit()
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .putExtra("language", "es").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        val ui = LinkTestUi(activity); ui.idle(); assertTrue(ui.has("Aprender"))
        ui.tap("app-settings"); assertFalse(ui.has("Language / Язык")); assertFalse(ui.has("Русский"))
        var restoreLocale: (() -> Unit)? = null
        instrumentation.runOnMainSync {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                val manager = activity.getSystemService(android.app.LocaleManager::class.java)
                val original = manager.applicationLocales
                restoreLocale = { manager.applicationLocales = original }
                manager.applicationLocales = android.os.LocaleList.forLanguageTags("fr")
            } else {
                val changed = Configuration(activity.resources.configuration).apply { setLocale(Locale.FRENCH) }
                @Suppress("DEPRECATION") activity.resources.updateConfiguration(changed, activity.resources.displayMetrics)
                activity.onConfigurationChanged(changed)
                activity.window.decorView.dispatchConfigurationChanged(changed)
            }
        }
        val deadline = android.os.SystemClock.elapsedRealtime() + 5000
        while (!ui.has("Paramètres") && android.os.SystemClock.elapsedRealtime() < deadline) ui.idle()
        assertTrue("System configuration changes must recompose translations", ui.has("Paramètres"))
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instrumentation.runOnMainSync {
                activity.getSystemService(android.app.LocaleManager::class.java).applicationLocales = android.os.LocaleList.forLanguageTags("tr,ru")
            }
            val fallbackDeadline = android.os.SystemClock.elapsedRealtime() + 5000
            while (!ui.has("Settings") && android.os.SystemClock.elapsedRealtime() < fallbackDeadline) ui.idle()
            assertTrue("Unknown primary must use English despite a supported secondary", ui.has("Settings"))
        }
        instrumentation.runOnMainSync { restoreLocale?.invoke() }
        assertFalse(ui.has("Language / Язык"))
        lateinit var measurer: androidx.compose.ui.text.TextMeasurer
        instrumentation.runOnMainSync { activity.setContent { MaterialTheme { measurer = rememberTextMeasurer() } } }
        ui.idle()
        val completed = DriveSession(lessons()[0], true).apply {
            direction = -1; repeat(180) { tick(.03f) {} }; direction = 0; tick(.02f) {}
        }.resultSnapshot()
        for (language in SUPPORTED_LANGUAGES) {
            instrumentation.runOnMainSync {
                val copy = localizedCopy(language)
                val ratio = copy.ratio(0, 10)
                val layout = measurer.measure(androidx.compose.ui.text.AnnotatedString(ratio),
                    layoutDirection = androidx.compose.ui.unit.LayoutDirection.Rtl)
                assertTrue("$language: ratio must retain mathematical order in RTL",
                    layout.getBoundingBox(ratio.indexOf(copy.n(0))).left <
                        layout.getBoundingBox(ratio.indexOf(copy.n(10))).left)
                val image = renderParkingResult(completed, copy, measurer)
                assertEquals(1080, image.width); assertEquals(1440, image.height)
                context.cacheDir.resolve("localization-card-$language.png").outputStream().use {
                    assertTrue(image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        }
        instrumentation.runOnMainSync { activity.finish() }
    }
}
