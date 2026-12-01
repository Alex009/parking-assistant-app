package ru.alex009.apps.parking.assistant

import android.content.Intent
import android.os.SystemClock
import android.os.Build
import android.view.inspector.WindowInspector
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.material.MaterialTheme
import androidx.compose.material.lightColors
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Checks actual Compose layout results, including ellipsis/clipping hidden by accessibility text. */
@RunWith(AndroidJUnit4::class)
class TextFitDeviceTest {
    @Test fun renderedTextFitsAndNavigationLabelsStayOnOneLine() {
        val args=InstrumentationRegistry.getArguments()
        val language=args.getString("language") ?: "ru"
        val page=args.getString("page") ?: "learn"
        val ru=language=="ru"
        val linkPage=page in listOf("parking-share","parking-import","parking-import-empty","parking-import-invalid","parking-import-duplicate")
        val savedParkingPage=linkPage || page in listOf("parking-library","parking-library-empty","parking-save","parking-unsaved","parking-delete")
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("parking_coach",0)
        ParkingLinkInbox.dismiss()
        val progress=LearningProgress.decode(prefs.getString("progress",null))
        if(page=="checkpoint") assertTrue("Earn a chapter before testing the checkpoint",progress.chapter>0)
        prefs.edit().putString("progress",progress.copy(celebratedChapter=if(page=="checkpoint") progress.chapter-1 else progress.chapter).encode()).commit()
        if(savedParkingPage) {
            val base=ParkingDraft.preset(0)
            var library=if(page=="parking-library-empty") ParkingLibrary() else ParkingLibrary()
                .save(if(ru) "У дома" else "At home",base).save(if(ru) "У работы" else "At work",ParkingDraft.preset(1))
            val shared=SharedParking(if(ru) "Гараж друга" else "Friend's garage",ParkingDraft.preset(2))
            if(page=="parking-import-duplicate") library=library.save(shared.name,shared.draft)
            val working=if(page=="parking-unsaved") base.copy(barriers=base.barriers.drop(1)) else base
            prefs.edit().putString("customLibrary",library.encode()).putString("customDraft",working.encode())
                .putString("customDraftId",if(library.entries.isEmpty()) "" else "1").commit()
            if(linkPage && page!="parking-share") ParkingLinkInbox.receive(when(page) {
                "parking-import-empty"->"";"parking-import-invalid"->"parkingcoach://p/not-a-valid-link";else->ParkingLinks.encode(shared)
            })
        }
        val launchPage=when {savedParkingPage->"custom";page in listOf("custom","dimensions")->"custom";page=="progress"->"progress";else->"learn"}
        val intent=Intent(context,MainActivity::class.java).putExtra("language",language).putExtra("page",launchPage)
        val drivingPage=page in listOf("driving","demo","hints","driving-options")
        if(drivingPage) intent.putExtra("lesson","route1-1")
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            SystemClock.sleep(700)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            if (page == "completion") {
                val fixture = DriveSession(lessons()[0], true)
                fixture.hits = (args.getString("contacts") ?: "0").toInt().coerceIn(0, 3)
                fixture.direction = -1; repeat(180) { fixture.tick(.03f) { } }
                fixture.direction = 0; fixture.tick(.02f) { }
                assertTrue("Completion fixture must finish through the motion model", fixture.complete)
                scenario.onActivity { activity ->
                    activity.setContent {
                        MaterialTheme(colors = lightColors(primary = Mint, onSurface = Ink)) {
                            ParkingResultDialog(fixture, localizedCopy(language), {}, {})
                        }
                    }
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync(); SystemClock.sleep(300)
            }
            fun tap(label:String) {
                var clicked=false
                scenario.onActivity { activity ->
                    fun scan(node:SemanticsNode) {
                        val matches=node.config.getOrNull(SemanticsProperties.TestTag)==label || node.config.getOrNull(SemanticsProperties.Text)?.any {it.text==label}==true ||
                            node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label)==true
                        if(matches && !clicked) {
                            var candidate:SemanticsNode?=node
                            while(candidate!=null) {
                                val action=candidate.config.getOrNull(SemanticsActions.OnClick)?.action
                                if(action!=null) { clicked=action();break };candidate=candidate.parent
                            }
                        }
                        node.children.forEach(::scan)
                    }
                    fun views(view:View) {
                        if(view is ViewRootForTest) scan(view.semanticsOwner.unmergedRootSemanticsNode)
                        if(view is ViewGroup) for(i in 0 until view.childCount) views(view.getChildAt(i))
                    }
                    val roots=if(Build.VERSION.SDK_INT>=29) WindowInspector.getGlobalWindowViews() else listOf(activity.window.decorView)
                    roots.asReversed().forEach(::views)
                }
                assertTrue("Missing action: $label",clicked)
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();SystemClock.sleep(300)
            }
            val localCopy = localizedCopy(language)
            when(page) {
                "navigation" -> listOf("nav-custom","nav-progress","nav-learn").forEach {tap(it)}
                "settings" -> tap(if(ru) "app-settings" else "app-settings")
                "dimensions" -> tap(localCopy.t(TextKey.dimensions))
                "demo" -> { tap(localCopy.t(TextKey.driving_options_and_hints));tap(localCopy.t(TextKey.show_maneuver)) }
                "hints" -> tap(localCopy.t(TextKey.step_hints))
                "driving-options" -> tap(localCopy.t(TextKey.driving_options_and_hints))
                "parking-library","parking-library-empty" -> tap(if(ru) "Сохранённые парковки" else "Saved parkings")
                "parking-save" -> tap(if(ru) "Сохранить" else "Save")
                "parking-unsaved" -> {tap(if(ru) "Сохранённые парковки" else "Saved parkings");tap(if(ru) "Новая парковка" else "New parking")}
                "parking-delete" -> {tap(if(ru) "Сохранённые парковки" else "Saved parkings");tap("saved-delete-2")}
                "parking-share" -> {tap(if(ru) "Сохранённые парковки" else "Saved parkings");tap("saved-share-2")}
            }
            var checked=0;var nav=0;var starRows=0;val problems=mutableListOf<String>()
            val resultBounds=mutableMapOf<String, androidx.compose.ui.geometry.Rect>()
            scenario.onActivity { activity ->
                fun visitText(node:SemanticsNode) {
                    node.config.getOrNull(SemanticsProperties.TestTag)?.let { tag ->
                        if(page=="completion" && tag.startsWith("result-")) resultBounds[tag]=node.boundsInWindow
                    }
                    if (page=="completion" && node.config.getOrNull(SemanticsProperties.TestTag)=="result-stars") {
                        starRows++
                        if (node.boundsInWindow.height+1f<node.size.height || node.boundsInWindow.width+1f<node.size.width)
                            problems += "Clipped result stars"
                    }
                    val results=mutableListOf<TextLayoutResult>()
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                    for(result in results) {
                        if(node.boundsInWindow.width<=0 || node.boundsInWindow.height<=0) continue
                        val text=result.layoutInput.text.text
                        checked++
                        // Intrinsic-width Material labels can report the wider original paragraph
                        // as didOverflowWidth. Compare the actual line spans instead.
                        val tooWide=(0 until result.lineCount).any { result.getLineRight(it)-result.getLineLeft(it)>result.size.width+1f }
                        val clipped=result.multiParagraph.didExceedMaxLines || result.multiParagraph.height>result.size.height+1f ||
                            (0 until result.lineCount).any { result.isLineEllipsized(it) }
                        if(tooWide || clipped) problems += "Overflow: $text (${result.size}, ${result.lineCount} lines, " +
                            "paragraphHeight=${result.multiParagraph.height}, maxLines=${result.multiParagraph.didExceedMaxLines}, " +
                            "lineWidths=${(0 until result.lineCount).map { result.getLineRight(it)-result.getLineLeft(it) }})"
                        if(page=="settings" && node.config.getOrNull(SemanticsProperties.TestTag)=="settings-heading" && node.boundsInWindow.height+1f<result.size.height)
                            problems += "Clipped settings heading"
                        if(page=="completion" && node.config.getOrNull(SemanticsProperties.TestTag)=="result-heading" && node.boundsInWindow.height+1f<result.size.height)
                            problems += "Clipped result heading"
                        if(page=="completion" && node.config.getOrNull(SemanticsProperties.TestTag)=="result-score" && node.boundsInWindow.height+1f<result.size.height)
                            problems += "Clipped result score"

                        if(node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("nav-")==true) {
                            nav++;if(node.boundsInWindow.height+1f<result.size.height) problems += "Clipped navigation: $text"
                            if(result.lineCount!=1) problems += "Wrapped navigation: $text"
                        }
                    }
                    node.children.forEach(::visitText)
                }
                fun visitView(view:View) {
                    if(view is ViewRootForTest) visitText(view.semanticsOwner.unmergedRootSemanticsNode)
                    if(view is ViewGroup) for(i in 0 until view.childCount) visitView(view.getChildAt(i))
                }
                val roots=if(Build.VERSION.SDK_INT>=29) WindowInspector.getGlobalWindowViews() else listOf(activity.window.decorView)
                roots.forEach(::visitView)
            }
            if(args.getString("capture")=="true") {
                InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { bitmap ->
                    context.cacheDir.resolve("text-fit.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
                    bitmap.recycle()
                }
            }
            assertTrue("Too few text labels inspected on $page: $checked",checked>=if(page=="demo") 5 else 6)
            if(page=="completion") assertEquals("Missing result stars",1,starRows)
            if(page=="completion") {
                val heading=resultBounds.getValue("result-heading"); val stars=resultBounds.getValue("result-stars"); val score=resultBounds.getValue("result-score")
                assertTrue("Result heading overlaps stars",heading.bottom<=stars.top+1f)
                assertTrue("Result stars overlap score",stars.bottom<=score.top+1f)
                val share=resultBounds.getValue("result-share")
                assertTrue("Result share action is not visible",share.height>0 && share.width>0)
            }
            if(!drivingPage && page!="completion") assertEquals("Missing navigation labels",3,nav)
            assertTrue("$language/$page: ${problems.joinToString("; ")}",problems.isEmpty())
        }
    }
}
