package ru.alex009.apps.parking.assistant

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal lateinit var appContext: Context
actual fun readPreference(key: String): String? = appContext.getSharedPreferences("parking_coach", Context.MODE_PRIVATE).getString(key, null)
actual fun writePreference(key: String, value: String) {
    appContext.getSharedPreferences("parking_coach", Context.MODE_PRIVATE).edit().putString(key, value).apply()
}
actual fun localDay(offset: Int): String {
    val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(day.time)
}
actual fun systemLanguage(): String = if (Locale.getDefault().language == "ru") "ru" else "en"
