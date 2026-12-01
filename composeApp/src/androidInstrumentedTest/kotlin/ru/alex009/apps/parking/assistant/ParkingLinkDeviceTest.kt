package ru.alex009.apps.parking.assistant

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ParkingLinkDeviceTest {
    @Test fun implicitColdAndWarmLinksPreviewThenAddWithoutReplacingLocalWork() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("parking_coach", 0)
        val local = ParkingLibrary().save("Локальная парковка", ParkingDraft.preset(1))
        val working = ParkingDraft.preset(0).let { it.copy(barriers = it.barriers.drop(1)) }
        prefs.edit().putString("customLibrary", local.encode()).putString("customDraft", working.encode()).putString("customDraftId", "1").commit()
        val shared = SavedParking(999, "Гараж друга 🚘", ParkingDraft.preset(2))
        val link = ParkingLinks.encode(shared)
        context.cacheDir.resolve("parking-link.txt").writeText(link)
        context.cacheDir.resolve("parking-link-legacy.txt").writeText("${shared.name}|${shared.draft.encode()}")
        fun view(value: String) = Intent(Intent.ACTION_VIEW, Uri.parse(value)).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        assertEquals(MainActivity::class.java.name, context.packageManager.resolveActivity(view(link), 0)?.activityInfo?.name)
        val activity = instrumentation.startActivitySync(view(link).putExtra("language", "ru")) as MainActivity
        try {
            val ui = LinkTestUi(activity)
            fun library() = ParkingLibrary.decode(prefs.getString("customLibrary", null))
            fun receive(value: String) { instrumentation.runOnMainSync { context.startActivity(view(value)) }; ui.idle() }
            ui.idle(); assertTrue(ui.has(shared.name)); assertEquals(local, library())
            ui.tap("Отмена"); assertEquals(local, library())
            receive(link)
            instrumentation.runOnMainSync {
                assertSame("Warm link must reuse the activity", activity, ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single())
            }
            ui.tap("parking-import-add")
            assertEquals(2, library().entries.size)
            val imported = library().entries.first()
            assertEquals(shared.name, imported.name); assertEquals(shared.draft.encode(), imported.draft.encode()); assertEquals(2L, imported.id)
            assertEquals(working, ParkingDraft.decode(prefs.getString("customDraft", null)))
            assertEquals("1", prefs.getString("customDraftId", null))
            ui.tap("К редактору")
            receive(link); assertTrue(ui.has("Эта парковка уже есть в сохранённых.")); ui.tap("parking-import-add")
            assertEquals(2, library().entries.size)
            ui.tap("К редактору")
            receive(link.dropLast(1) + if (link.last() == 'A') "B" else "A")
            assertTrue(ui.disabled("parking-import-add")); assertEquals(2, library().entries.size); ui.tap("Отмена")
            ui.tap("Сохранённые парковки"); ui.tap("Добавить по ссылке")
            ui.replaceText("parking-import-link", link); assertTrue(ui.has(shared.name)); ui.tap("parking-import-add")
            assertEquals(2, library().entries.size)
            ui.tap("saved-share-2"); ui.tap("Копировать ссылку")
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals(link, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            ui.tap("Готово")
            ui.tap("Добавить по ссылке"); ui.tap("Вставить ссылку"); assertTrue(ui.has(shared.name)); ui.tap("Отмена")
            assertEquals(2, library().entries.size)
            assertEquals(working, ParkingDraft.decode(prefs.getString("customDraft", null)))
            assertEquals(local.entries.single(), library().entries.last())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
}

internal class LinkTestUi(private val activity: MainActivity) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    fun idle() { instrumentation.waitForIdleSync(); SystemClock.sleep(220) }
    private fun nodes(visit: (SemanticsNode) -> Unit) {
        instrumentation.runOnMainSync {
            fun scan(node: SemanticsNode) { visit(node); node.children.forEach(::scan) }
            fun views(view: View) {
                if (view is ViewRootForTest) scan(view.semanticsOwner.unmergedRootSemanticsNode)
                if (view is ViewGroup) for (i in 0 until view.childCount) views(view.getChildAt(i))
            }
            val roots = if (Build.VERSION.SDK_INT >= 29) WindowInspector.getGlobalWindowViews() else listOf(activity.window.decorView)
            roots.asReversed().forEach(::views)
        }
    }
    private fun matches(node: SemanticsNode, label: String) = node.config.getOrNull(SemanticsProperties.TestTag) == label ||
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true
    fun has(label: String): Boolean { var found = false; nodes { if (matches(it, label) && it.boundsInWindow.height > 0) found = true }; return found }
    fun disabled(label: String): Boolean { var disabled = false; nodes { if (matches(it, label)) disabled = it.config.contains(SemanticsProperties.Disabled) }; return disabled }
    fun tap(label: String) {
        var clicked = false
        nodes { node ->
            if (!clicked && matches(node, label)) {
                var candidate: SemanticsNode? = node
                while (candidate != null) {
                    candidate.config.getOrNull(SemanticsActions.OnClick)?.action?.let { clicked = it() }
                    if (clicked) break
                    candidate = candidate.parent
                }
            }
        }
        assertTrue("Missing action: $label", clicked); idle()
    }
    fun replaceText(tag: String, value: String) {
        var changed = false
        fun set(node: SemanticsNode) {
            if (!changed) node.config.getOrNull(SemanticsActions.SetText)?.action?.let { changed = it(AnnotatedString(value)) }
            node.children.forEach(::set)
        }
        nodes { if (matches(it, tag)) set(it) }
        assertTrue("Missing input: $tag", changed); idle()
    }
}
