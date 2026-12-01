package ru.alex009.apps.parking.assistant

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat
import java.util.Locale

private class AndroidLocalizer(context: Context) : NativeLocalizer {
    private val original = context.resources.configuration
    private val locale = if (Build.VERSION.SDK_INT >= 24) original.locales[0] else @Suppress("DEPRECATION") original.locale
    // Use the primary system language. An unsupported primary must use English,
    // rather than accidentally selecting a supported secondary language.
    private val resources = context.createConfigurationContext(Configuration(original).apply { setLocale(locale) }).resources
    override val language = supportedLanguage(locale.toLanguageTag())
    override val rtl get() = language == "ar"
    override fun text(key: String, arguments: List<String>): String = resources.getString(nativeStringId(TextKey.valueOf(key)), *arguments.toTypedArray())
    override fun quantity(key: String, count: Int, arguments: List<String>): String = resources.getQuantityString(nativeQuantityId(QuantityKey.valueOf(key)), count, *arguments.toTypedArray())
    private val formatters = mutableMapOf<Int, NumberFormat>()
    override fun number(value: Double, fractions: Int): String = synchronized(formatters) {
        formatters.getOrPut(fractions) { NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false; maximumFractionDigits = fractions; minimumFractionDigits = 0
        } }.format(value)
    }
}

actual fun nativeLocalizer(language: String?): NativeLocalizer {
    val config = Configuration(appContext.resources.configuration)
    if(language != null) config.setLocale(Locale.forLanguageTag(language))
    return AndroidLocalizer(appContext.createConfigurationContext(config))
}
// Compose 1.7 lint loses the common-source constructor return type; this remember returns Copy.
@android.annotation.SuppressLint("RememberReturnType")
@Composable actual fun rememberSystemCopy(): Copy {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember<Copy>(context, Configuration(configuration)) {
        Copy(AndroidLocalizer(context.createConfigurationContext(Configuration(configuration))))
    }
}
