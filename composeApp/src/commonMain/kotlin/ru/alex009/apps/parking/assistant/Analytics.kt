package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** Native Firebase adapters keep the shared game independent of a particular SDK. */
interface AnalyticsSink {
    fun configure(enabled: Boolean)
    fun log(name: String, strings: Map<String, String>, integers: Map<String, Long>)
    fun property(name: String, value: String)
}

internal data class AnalyticsEvent(val name: String, val strings: Map<String, String> = emptyMap(), val integers: Map<String, Long> = emptyMap())

object Analytics {
    private var sink: AnalyticsSink? = null
    var enabled = false; private set
    internal var generation = 0; private set
    private var bootstrapped = false
    private var persistence = false
    private val screens = mutableListOf<Pair<Any, String>>()
    private var reportedScreen: String? = null

    fun bootstrap(sink: AnalyticsSink) {
        install(sink, readPreference("analyticsEnabled") != "false")
        persistence = true
        val cohort = readPreference("analyticsCohort") ?: if (
            readPreference("progress") != null || readPreference("language") != null || readPreference("customDraft") != null
        ) "existing" else "new"
        writePreference("analyticsCohort", cohort)
        if (enabled) runCatching { sink.property("player_cohort", cohort) }
        if (!bootstrapped) {
            bootstrapped = true
            event("analytics_ready", "player_cohort" to cohort)
            // A process can disappear without a dispose callback. This is an interrupted attempt,
            // not a fabricated failure; the last checkpoint may precede the actual exit.
            readPreference("analyticsPending")?.let { PendingAttempt.decode(it) }?.let {
                emit(it.copy(name = "level_interrupted", strings = it.strings + ("outcome" to "process_restart")))
            }
            writePreference("analyticsPending", "")
        }
    }
    internal fun install(adapter: AnalyticsSink, collect: Boolean) {
        generation++
        sink = adapter; enabled = collect
        runCatching { adapter.configure(collect) }
        reportedScreen = null
    }
    fun setEnabled(collect: Boolean) {
        generation++
        enabled = collect
        runCatching { sink?.configure(collect) }
        if (persistence) {
            writePreference("analyticsEnabled", collect.toString())
            if (!collect) writePreference("analyticsPending", "")
        }
        reportedScreen = null
        if (collect) reportScreen()
    }
    internal fun emit(event: AnalyticsEvent) {
        if (!enabled) return
        // Boundaries are checked here so an invalid future event never reaches Firebase.
        require(event.name.matches(Regex("[a-z][a-z0-9_]{0,39}")))
        require(event.strings.size + event.integers.size < 25)
        require((event.strings.keys + event.integers.keys).all { it.matches(Regex("[a-z][a-z0-9_]{0,39}")) })
        require(event.strings.values.all { it.length <= 100 })
        runCatching { sink?.log(event.name, event.strings, event.integers + ("schema_version" to 1L)) }
    }
    internal fun event(name: String, vararg params: Pair<String, Any>) {
        val strings = params.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
        val integers = params.mapNotNull { (k, v) -> when (v) {
            is Boolean -> k to if (v) 1L else 0L
            is Number -> k to v.toLong()
            else -> null
        } }.toMap()
        emit(AnalyticsEvent(name, strings, integers))
    }
    internal fun feature(feature: String, action: String) = event("feature_use", "feature" to feature, "action" to action)
    internal fun profile(language: String, progress: LearningProgress) {
        if (!enabled) return
        val stage = when (progress.routeCompleted) { 0 -> "new"; in 1..9 -> "first_block"; in 10..29 -> "blocks_2_3"; else -> "established" }
        runCatching {
            sink?.property("app_language", if (language == "ru") "ru" else "en")
            sink?.property("progress_stage", stage)
        }
    }
    internal fun checkpoint(event: AnalyticsEvent?) {
        if (persistence) writePreference("analyticsPending", if (enabled && event != null) PendingAttempt.encode(event) else "")
    }
    internal fun enterScreen(token: Any, name: String) { screens += token to name; reportScreen() }
    internal fun leaveScreen(token: Any) { screens.removeAll { it.first === token }; reportScreen() }
    private fun reportScreen() {
        val name = screens.lastOrNull()?.second ?: return
        if (enabled && reportedScreen != name) {
            event("screen_view", "screen_name" to name, "screen_class" to "ParkingCoach")
            reportedScreen = name
        }
    }
}

/** Values are bounded enums/canonical level IDs and integer measurements, never user input. */
internal object PendingAttempt {
    fun encode(event: AnalyticsEvent): String = (listOf("1") + event.strings.map { "s:${it.key}:${it.value}" } + event.integers.map { "n:${it.key}:${it.value}" }).joinToString("|")
    fun decode(value: String): AnalyticsEvent? = runCatching {
        val parts = value.split('|'); require(parts.first() == "1" && parts.size <= 25)
        val strings = mutableMapOf<String, String>(); val integers = mutableMapOf<String, Long>()
        parts.drop(1).forEach { val p = it.split(':'); require(p.size == 3)
            if (p[0] == "s") strings[p[1]] = p[2] else { require(p[0] == "n"); integers[p[1]] = p[2].toLong() }
        }
        require(strings["level_type"] in listOf("campaign", "basic", "daily", "custom"))
        require(strings.values.all { it.matches(Regex("[a-zA-Z0-9_-]{1,60}")) })
        require((strings.keys + integers.keys).all { it.matches(Regex("[a-z][a-z0-9_]{0,39}")) })
        AnalyticsEvent("level_interrupted", strings, integers)
    }.getOrNull()
}

@Composable internal fun AnalyticsScreen(name: String) {
    DisposableEffect(name) {
        val token = Any(); Analytics.enterScreen(token, name)
        onDispose { Analytics.leaveScreen(token) }
    }
}

internal fun Lesson.analyticsContext(): AnalyticsEvent {
    val route = campaignIndex(id)
    val type = when { custom -> "custom"; route != null -> "campaign"; id.startsWith("daily-") -> "daily"; else -> "basic" }
    val canonical = when(type) { "campaign" -> "route_${route!! + 1}"; "basic" -> "basic_$number"; else -> type }
    return AnalyticsEvent("level_start", mapOf("level_type" to type, "level_name" to canonical),
        mapOf("level_number" to (route?.plus(1) ?: if(type == "basic") number else 0).toLong(),
            "chapter" to (route?.let { it / CHAPTER_SIZE + 1 } ?: 0).toLong(),
            "has_reference" to if(steps.isNotEmpty()) 1L else 0L,
            "saved_layout" to if(custom && id != "custom") 1L else 0L))
}
