package ru.alex009.apps.parking.assistant

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

internal class FirebaseAnalyticsSink : AnalyticsSink {
    private val firebase = FirebaseAnalytics.getInstance(appContext)
    override fun configure(enabled: Boolean) {
        firebase.setConsent(mapOf(
            FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED,
            FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.DENIED,
            FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED))
        firebase.setAnalyticsCollectionEnabled(enabled)
        firebase.setUserProperty("build_type", if (appContext.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) "debug" else "release")
    }
    override fun log(name: String, strings: Map<String, String>, integers: Map<String, Long>) {
        firebase.logEvent(name, Bundle().apply {
            strings.forEach { (key, value) -> putString(key, value) }
            integers.forEach { (key, value) -> putLong(key, value) }
        })
    }
    override fun property(name: String, value: String) = firebase.setUserProperty(name, value)
}
