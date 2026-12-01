package ru.alex009.apps.parking.assistant

import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.UIKit.*

@OptIn(ExperimentalForeignApi::class)
actual fun shareParkingLink(link: String) {
    val window = UIApplication.sharedApplication.connectedScenes.mapNotNull { it as? UIWindowScene }
        .flatMap { it.windows.filterIsInstance<UIWindow>() }.firstOrNull { it.isKeyWindow() }
        ?: UIApplication.sharedApplication.keyWindow
    var presenter = window?.rootViewController ?: return
    while (presenter.presentedViewController != null) presenter = presenter.presentedViewController!!
    val sheet = UIActivityViewController(activityItems = listOf(link), applicationActivities = null)
    sheet.popoverPresentationController?.sourceView = presenter.view
    sheet.popoverPresentationController?.sourceRect = CGRectMake(0.0, 0.0, 1.0, 1.0)
    presenter.presentViewController(sheet, animated = true, completion = null)
}
