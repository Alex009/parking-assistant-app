package ru.alex009.apps.parking.assistant

import android.content.Intent
import android.os.SystemClock
import android.os.Build
import android.view.inspector.WindowInspector
import android.view.View
import android.view.ViewGroup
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
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("parking_coach",0)
        val progress=LearningProgress.decode(prefs.getString("progress",null))
        if(page=="checkpoint") assertTrue("Earn a chapter before testing the checkpoint",progress.chapter>0)
        prefs.edit().putString("progress",progress.copy(celebratedChapter=if(page=="checkpoint") progress.chapter-1 else progress.chapter).encode()).commit()
        val launchPage=when(page) {"custom","dimensions"->"custom";"progress"->"progress";else->"learn"}
        val intent=Intent(context,MainActivity::class.java).putExtra("language",language).putExtra("page",launchPage)
        if(page=="driving" || page=="demo") intent.putExtra("lesson","route1-1")
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            SystemClock.sleep(700)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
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
                    roots.forEach(::views)
                }
                assertTrue("Missing action: $label",clicked)
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();SystemClock.sleep(300)
            }
            val ru=language=="ru"
            when(page) {
                "navigation" -> listOf("nav-custom","nav-progress","nav-learn").forEach {tap(it)}
                "settings" -> tap(if(ru) "Настройки и язык" else "Settings and language")
                "dimensions" -> tap(if(ru) "Размеры" else "Dimensions")
                "demo" -> { tap(if(ru) "Управление и подсказки" else "Driving options and hints");tap(if(ru) "Показать манёвр" else "Show maneuver") }
            }
            var checked=0;var nav=0;val problems=mutableListOf<String>()
            scenario.onActivity { activity ->
                fun visitText(node:SemanticsNode) {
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
                        if(tooWide || clipped) problems += "Overflow: $text (${result.size}, ${result.lineCount} lines)"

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
            assertTrue("No text inspected on $page",checked>5)
            if(page!="driving" && page!="demo") assertEquals("Missing navigation labels",3,nav)
            assertTrue("$language/$page: ${problems.joinToString("; ")}",problems.isEmpty())
        }
    }
}
