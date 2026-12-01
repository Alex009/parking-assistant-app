package ru.alex009.apps.parking.assistant

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedParkingDeviceTest {
    @Test fun saveCopyReopenPracticeAndProtectUnsavedEdits() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("parking_coach", 0)
        val original = ParkingDraft.preset(1)
        prefs.edit().remove("customLibrary").remove("customDraftId").putString("customDraft", original.encode()).commit()
        val intent = Intent(context, MainActivity::class.java).putExtra("page", "custom").putExtra("language", "ru")
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            fun idle() { instrumentation.waitForIdleSync(); SystemClock.sleep(150) }
            fun nodes(visit: (SemanticsNode) -> Unit) {
                scenario.onActivity { activity ->
                    fun scan(node: SemanticsNode) { visit(node); node.children.forEach(::scan) }
                    fun views(view: View) {
                        if (view is ViewRootForTest) scan(view.semanticsOwner.unmergedRootSemanticsNode)
                        if (view is ViewGroup) for (i in 0 until view.childCount) views(view.getChildAt(i))
                    }
                    val roots = if (Build.VERSION.SDK_INT >= 29) WindowInspector.getGlobalWindowViews() else listOf(activity.window.decorView)
                    roots.asReversed().forEach(::views)
                }
            }
            fun matches(node: SemanticsNode, label: String) = node.config.getOrNull(SemanticsProperties.TestTag) == label ||
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true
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
            fun name(value: String) {
                var changed = false
                fun set(node: SemanticsNode) {
                    if (!changed) node.config.getOrNull(SemanticsActions.SetText)?.action?.let { changed = it(AnnotatedString(value)) }
                    node.children.forEach(::set)
                }
                nodes { if (matches(it, "parking-name")) set(it) }
                assertTrue("Missing name field", changed); idle()
            }
            fun removeObstacle() {
                var selected = false
                nodes { node ->
                    if (!selected) node.config.getOrNull(SemanticsActions.CustomActions)?.firstOrNull { it.label == "Выбрать препятствие 1" }?.let { selected = it.action() }
                }
                assertTrue(selected); idle(); tap("Удалить выбранное препятствие")
            }
            fun library() = ParkingLibrary.decode(prefs.getString("customLibrary", null))
            fun working() = ParkingDraft.decode(prefs.getString("customDraft", null))

            idle()
            assertEquals(original, working()); assertTrue(library().entries.isEmpty())
            tap("Сохранить"); name("У дома"); tap("Сохранить")
            val firstId = library().entries.single().id
            assertEquals(original, library().entries.single().draft)
            removeObstacle()
            tap("Сохранить"); name("У дома — вариант"); tap("Сохранить отдельным вариантом"); tap("Сохранить")
            assertEquals(2, library().entries.size)
            val copyId = library().entries.first().id
            assertNotEquals(firstId, copyId); assertEquals(original, library().entries.last().draft)
            assertEquals(original.barriers.size - 1, library().entries.first().draft.barriers.size)

            tap("Сохранённые парковки"); tap("saved-edit-$firstId")
            assertEquals(original, working())
            tap("Сохранённые парковки"); tap("saved-practice-$firstId")
            tap("Управление и подсказки"); tap("К редактору")
            assertEquals(firstId.toString(), prefs.getString("customDraftId", null)); assertEquals(original, working())

            removeObstacle()
            tap("Сохранённые парковки"); tap("saved-edit-$firstId")
            tap("Сохранить"); name("У дома — правка"); tap("Сохранить")
            val updated = library().entries.first { it.id == firstId }
            assertEquals("У дома — правка", updated.name); assertEquals(original.barriers.size - 1, updated.draft.barriers.size)
            assertEquals(updated.draft, working()); assertEquals(2, library().entries.size)

            scenario.recreate(); idle()
            assertEquals(updated.draft, working())
            tap("Сохранённые парковки"); tap("saved-practice-$firstId")
            tap("Управление и подсказки"); tap("К редактору")
            assertEquals(updated.draft, working())
            tap("Сохранённые парковки"); tap("saved-delete-$copyId"); tap("Отмена")
            assertEquals(2, library().entries.size)
            tap("saved-delete-$copyId"); tap("Удалить")
            assertEquals(listOf(firstId), library().entries.map { it.id })
            tap("Новая парковка")
            assertEquals(ParkingDraft.preset(0), working()); assertEquals("", prefs.getString("customDraftId", null))
            tap("Сохранить"); name("У работы"); tap("Сохранить")
            assertEquals(2, library().entries.size); assertTrue(library().entries.first().id > copyId)
            assertEquals(updated.draft, library().entries.last().draft)
        }
    }
}
