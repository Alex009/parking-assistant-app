package ru.alex009.apps.parking.assistant

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.ExperimentalComposeApi
import androidx.compose.ui.platform.AccessibilitySyncOptions

@OptIn(ExperimentalComposeApi::class)
fun MainViewController(startLesson: String? = null, startPage: String? = null, uiTesting: Boolean = false) = ComposeUIViewController(configure = {
    // Compose 1.7 requires explicit synchronization for XCTest; keep production lazy.
    if (uiTesting) accessibilitySyncOptions = AccessibilitySyncOptions.Always(debugLogger = null)
}) {
    App(startLesson = startLesson, startPage = startPage)
}
fun receiveParkingLink(url: String) { ParkingLinkInbox.receive(url) }
