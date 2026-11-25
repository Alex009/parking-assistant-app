package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.Composable

@Composable expect fun HandleBack(enabled: Boolean, onBack: () -> Unit)
