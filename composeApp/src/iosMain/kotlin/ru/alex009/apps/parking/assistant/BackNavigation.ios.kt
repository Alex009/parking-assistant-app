package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.*
import androidx.compose.ui.interop.LocalUIViewController
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.Foundation.NSSelectorFromString
import platform.UIKit.*
import platform.darwin.NSObject
import kotlin.math.abs

@OptIn(ExperimentalForeignApi::class)
@Composable actual fun HandleBack(enabled: Boolean, onBack: () -> Unit) {
    val controller = LocalUIViewController.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(controller, enabled, rtl) {
        val target = BackGestureTarget(rtl) { latest() }
        val gesture = UIScreenEdgePanGestureRecognizer(target, NSSelectorFromString("handle:"))
        gesture.delegate = target
        gesture.edges = if (rtl) UIRectEdgeRight else UIRectEdgeLeft
        gesture.enabled = enabled
        controller.view.addGestureRecognizer(gesture)
        onDispose {
            controller.view.removeGestureRecognizer(gesture)
            // UIKit doesn't retain a recognizer's target.
            gesture.removeTarget(target, NSSelectorFromString("handle:"))
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class BackGestureTarget(private val rtl: Boolean, private val back: () -> Unit) : NSObject(), UIGestureRecognizerDelegateProtocol {
    // Compose has its own touch recognizer; it must not cancel UIKit's edge gesture.
    override fun gestureRecognizer(gestureRecognizer: UIGestureRecognizer,
        shouldRecognizeSimultaneouslyWithGestureRecognizer: UIGestureRecognizer): Boolean = true

    @ObjCAction fun handle(gesture: UIScreenEdgePanGestureRecognizer) {
        if (gesture.state != UIGestureRecognizerStateEnded) return
        gesture.translationInView(gesture.view).useContents {
            // Only a completed inward edge swipe navigates; short or vertical drags cancel.
            val inward = if (rtl) -x else x
            if (inward >= 80.0 && inward > abs(y)) back()
        }
    }
}
