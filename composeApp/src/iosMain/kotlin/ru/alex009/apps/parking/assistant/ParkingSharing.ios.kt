package ru.alex009.apps.parking.assistant

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import kotlinx.coroutines.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.CoreGraphics.CGRectMake
import platform.UIKit.*

@OptIn(ExperimentalForeignApi::class)
actual fun shareParkingLink(link: String) {
    presentShareSheet(listOf(link))
}

@OptIn(ExperimentalForeignApi::class)
private fun presentShareSheet(items: List<Any>) {
    val window = UIApplication.sharedApplication.connectedScenes.mapNotNull { it as? UIWindowScene }
        .flatMap { it.windows.filterIsInstance<UIWindow>() }.firstOrNull { it.isKeyWindow() }
        ?: UIApplication.sharedApplication.keyWindow
    var presenter = window?.rootViewController ?: return
    while (presenter.presentedViewController != null) presenter = presenter.presentedViewController!!
    val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
    sheet.popoverPresentationController?.sourceView = presenter.view
    sheet.popoverPresentationController?.sourceRect = CGRectMake(0.0, 0.0, 1.0, 1.0)
    presenter.presentViewController(sheet, animated = true, completion = null)
}

@OptIn(ExperimentalForeignApi::class)
internal actual suspend fun shareResultImage(image: ImageBitmap, caption: String) {
    val bytes = withContext(Dispatchers.Default) {
        val raster = Image.makeFromBitmap(image.asSkiaBitmap())
        try {
            val data = checkNotNull(raster.encodeToData(EncodedImageFormat.PNG))
            try { data.bytes } finally { data.close() }
        } finally { raster.close() }
    }
    withContext(Dispatchers.Main) {
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val photo = checkNotNull(UIImage(data = data))
        presentShareSheet(listOf(photo, caption))
    }
}
