package ru.alex009.apps.parking.assistant

import platform.Foundation.*

actual fun readPreference(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)
actual fun writePreference(key: String, value: String) { NSUserDefaults.standardUserDefaults.setObject(value, key) }
actual fun localDay(offset: Int): String {
    val date = NSCalendar.currentCalendar.dateByAddingUnit(NSCalendarUnitDay, offset.toLong(), NSDate(), 0u) ?: NSDate()
    return NSDateFormatter().apply { dateFormat = "yyyy-MM-dd"; locale = NSLocale("en_US_POSIX") }.stringFromDate(date)
}
actual fun systemLanguage(): String = if ((NSLocale.preferredLanguages.firstOrNull() as? String)?.startsWith("ru") == true) "ru" else "en"
