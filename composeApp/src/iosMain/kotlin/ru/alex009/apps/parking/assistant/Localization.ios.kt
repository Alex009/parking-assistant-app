package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.*
import androidx.compose.ui.text.intl.Locale
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner

actual fun nativeLocalizer(language: String?): NativeLocalizer = Localization.create(language)
@Composable actual fun rememberSystemCopy(): Copy {
    val locale = Locale.current
    var revision by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            // Re-read the primary language and regional formats after a visit to system Settings.
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return remember(locale, revision) { Copy(nativeLocalizer()) }
}
