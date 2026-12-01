package ru.alex009.apps.parking.assistant

import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController() = ComposeUIViewController { App() }
fun receiveParkingLink(url: String) { ParkingLinkInbox.receive(url) }
