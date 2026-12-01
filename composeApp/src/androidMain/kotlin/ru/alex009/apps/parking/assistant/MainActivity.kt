package ru.alex009.apps.parking.assistant

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContext = applicationContext
        Analytics.bootstrap(FirebaseAnalyticsSink())
        receiveLink(intent)
        enableEdgeToEdge()
        val capture = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        setContent {
            App(
                startLesson = if (capture) intent.getStringExtra("lesson") else null,
                startLanguage = if (capture) intent.getStringExtra("language") else null,
                startPage = if (capture) intent.getStringExtra("page") else null,
            )
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveLink(intent)
    }
    private fun receiveLink(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW && !intent.getBooleanExtra("parkingLinkReceived", false)) intent.dataString?.let {
            ParkingLinkInbox.receive(it)
            intent.putExtra("parkingLinkReceived", true)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    // Run the app to preview persistent progress and the interactive simulator.
}
