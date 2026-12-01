package ru.alex009.apps.parking.assistant

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.material.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.zip.CRC32

@RunWith(AndroidJUnit4::class)
class ResultShareDeviceTest {
    @Test fun earnedResultsRenderToPngAndShareTheImageWithDownloadLink() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        fun finished(contacts: Int): DriveSession {
            val s = DriveSession(lessons()[1], true); s.hits = contacts
            s.lesson.steps.forEach { step ->
                s.steering = step.steering; s.direction = if (step.distance < 0) -1 else 1
                var ticks = 0
                while (s.direction != 0 && ticks++ < 2000) s.tick(.02f) { }
                assertFalse(s.contact); assertFalse(s.boundary)
            }
            s.direction = 0; s.tick(.02f) { }; assertTrue(s.complete); return s
        }
        val shown = finished(0)
        lateinit var measurer: TextMeasurer
        instrumentation.runOnMainSync { activity.setContent { MaterialTheme {
            measurer = rememberTextMeasurer()
            ParkingResultDialog(shown, localizedCopy("ru"), {}, {})
        } } }
        val ui = LinkTestUi(activity); ui.idle()
        val uris = mutableSetOf<Uri>(); val hashes = mutableSetOf<Long>()
        for (language in listOf("ru", "en")) for (contacts in 0..2) {
            val session = finished(contacts); val snapshot = session.resultSnapshot(); val copy = localizedCopy(language)
            lateinit var bitmap: androidx.compose.ui.graphics.ImageBitmap
            instrumentation.runOnMainSync { bitmap = renderParkingResult(snapshot, copy, measurer) }
            assertEquals(RESULT_IMAGE_WIDTH, bitmap.width); assertEquals(RESULT_IMAGE_HEIGHT, bitmap.height)
            val pixels = bitmap.asAndroidBitmap()
            var car = 0; var path = 0; var background = 0
            for (y in 450 until 1238 step 3) for (x in 50 until 1030 step 3) when (pixels.getPixel(x, y)) {
                BrightMint.toArgb() -> car++
                Gold.toArgb() -> path++
                MapBackground.toArgb() -> background++
            }
            assertTrue("Actual car missing from result scene", car > 10)
            assertTrue("Actual driven path missing from result scene", path > 5)
            assertTrue("Scene missing from image", background > 1000)
            val send = runBlocking { resultImageIntent(bitmap, snapshot.caption(copy)) }
            val uri = if (Build.VERSION.SDK_INT >= 33) send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            assertNotNull(uri); uri!!
            assertEquals("content", uri.scheme); assertEquals("${context.packageName}.result-images", uri.authority)
            assertEquals("image/png", send.type); assertEquals("image/png", context.contentResolver.getType(uri))
            assertEquals(snapshot.caption(copy), send.getStringExtra(Intent.EXTRA_TEXT))
            assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains(APP_DOWNLOAD_URL))
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(0, send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            assertEquals(uri, send.clipData?.getItemAt(0)?.uri); assertTrue(uris.add(uri))
            val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            assertEquals(1080, decoded.width); assertEquals(1440, decoded.height)
            assertTrue(hashes.add(CRC32().apply { update(bytes) }.value))
            context.cacheDir.resolve("result-card-$language-${snapshot.stars}.png").writeBytes(bytes)
            session.reset()
            assertArrayEquals("Receiver must still be able to read the frozen result", bytes, context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
            decoded.recycle()
        }
        val longName = shown.resultSnapshot().let { it.copy(lesson = it.lesson.copy(title = LiteralText("Ш".repeat(80)))) }
        lateinit var longImage: androidx.compose.ui.graphics.ImageBitmap
        instrumentation.runOnMainSync { longImage = renderParkingResult(longName, localizedCopy("ru"), measurer) }
        context.cacheDir.resolve("result-card-long.png").outputStream().use { longImage.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        ui.tap("result-share")
        // The script verifies the native chooser. No recipient is selected and no message is sent.
    }
}
