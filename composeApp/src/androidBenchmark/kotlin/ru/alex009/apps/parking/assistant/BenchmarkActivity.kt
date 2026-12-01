package ru.alex009.apps.parking.assistant

import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import java.util.Locale

/** Fixtures exist only in the isolated, non-debuggable benchmark variant. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class BenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContext = applicationContext
        val config = Configuration(resources.configuration).apply { setLocale(Locale.ENGLISH) }
        @Suppress("DEPRECATION") resources.updateConfiguration(config, resources.displayMetrics)
        val scenario = intent.getStringExtra("scenario") ?: "journey"
        val completed = if (scenario == "atlas") 800 else 80
        val progress = LearningProgress(best = (0 until completed).associate { "route1-$it" to 3 },
            practices = completed, celebratedChapter = completed / 10)
        writePreference("progress", progress.encode())
        writePreference("analyticsEnabled", "false")
        writePreference("customDraft", ParkingDraft.preset(0).encode())
        writePreference("customDraftId", "")
        Analytics.bootstrap(FirebaseAnalyticsSink())
        enableEdgeToEdge()
        setContent {
            Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }.testTag("benchmark-root")) {
                App(startLesson = if (scenario == "driving") "parallel" else null,
                    startPage = if (scenario == "editor") "custom" else "learn")
            }
        }
    }
}
