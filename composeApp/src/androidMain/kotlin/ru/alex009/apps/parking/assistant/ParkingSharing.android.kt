package ru.alex009.apps.parking.assistant

import android.content.Intent
import android.content.ClipData
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

class ResultImageProvider : FileProvider()

actual fun shareParkingLink(link: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, link) }
    appContext.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** A new immutable file for every share: receivers may load the URI after this call returns. */
internal suspend fun resultImageIntent(image: ImageBitmap, caption: String): Intent {
    val file = withContext(Dispatchers.IO) {
        val directory = File(appContext.cacheDir, "parking-results").apply { check(isDirectory || mkdirs()) }
        val expiry = System.currentTimeMillis() - 48L * 60 * 60 * 1000
        directory.listFiles()?.filter { it.name.endsWith(".png") && it.lastModified() < expiry }?.forEach { it.delete() }
        File(directory, "result-${UUID.randomUUID()}.png").also { file ->
            try { file.outputStream().use { check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            catch (error: Exception) { file.delete(); throw error }
        }
    }
    val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.result-images", file)
    return Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        putExtra(Intent.EXTRA_SUBJECT, "Parking Coach")
        clipData = ClipData.newUri(appContext.contentResolver, "Parking Coach result", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

internal actual suspend fun shareResultImage(image: ImageBitmap, caption: String) {
    val send = resultImageIntent(image, caption)
    withContext(Dispatchers.Main) {
        appContext.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
