package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.Composable

val SUPPORTED_LANGUAGES = setOf("en", "ru", "es", "fr", "de", "pt", "zh", "ja", "ko", "hi", "ar", "id")
fun supportedLanguage(tag: String): String = tag.substringBefore('-').substringBefore('_').lowercase()
    .let { if (it == "in") "id" else it }.takeIf { it in SUPPORTED_LANGUAGES } ?: "en"

sealed interface LocalizedText
data class LiteralText(val value: String) : LocalizedText
data class PlannedInstruction(val reverse: Boolean, val degrees: Int) : LocalizedText

/** Native Resources/Bundle own language fallback, formatting and plural selection. */
interface NativeLocalizer {
    val language: String
    val rtl: Boolean
    fun text(key: String, arguments: List<String>): String
    fun quantity(key: String, count: Int, arguments: List<String>): String
    fun number(value: Double, fractions: Int): String
}
interface LocalizerFactory { fun create(language: String?): NativeLocalizer }
object Localization {
    private var factory: LocalizerFactory? = null
    fun install(factory: LocalizerFactory) { this.factory = factory }
    internal fun create(language: String?): NativeLocalizer = checkNotNull(factory) { "Native localization has not been installed" }.create(language)
}

expect fun nativeLocalizer(language: String? = null): NativeLocalizer
@Composable expect fun rememberSystemCopy(): Copy

class Copy internal constructor(private val localizer: NativeLocalizer) {
    val language get() = localizer.language
    val rtl get() = localizer.rtl
    fun t(key: TextKey, vararg arguments: Any): String = localizer.text(key.name, arguments.map(::argument))
    fun q(key: QuantityKey, count: Int, vararg arguments: Any): String = localizer.quantity(key.name, count, arguments.map(::argument))
    fun n(value: Number, fractions: Int = if(value is Float || value is Double) 1 else 0): String = localizer.number(value.toDouble(), fractions)
    private fun argument(value: Any) = if (value is Number) n(value) else value.toString()
    // Arabic digits are bidi class AN. Strong LTR marks keep the separator and
    // the two numbers in mathematical order even inside an RTL paragraph.
    fun ratio(value: Int, total: Int): String = "\u2066${n(value)}\u200e / \u200e${n(total)}\u2069"
    fun resolve(text: LocalizedText): String = when(text) {
        is TextKey -> t(text)
        is LiteralText -> text.value
        is PlannedInstruction -> when {
            text.degrees == 0 -> t(if(text.reverse) TextKey.planned_reverse_center else TextKey.planned_forward_center)
            text.reverse -> t(if(text.degrees < 0) TextKey.planned_reverse_left else TextKey.planned_reverse_right, kotlin.math.abs(text.degrees))
            else -> t(if(text.degrees < 0) TextKey.planned_forward_left else TextKey.planned_forward_right, kotlin.math.abs(text.degrees))
        }
    }
    fun title(lesson: Lesson) = resolve(lesson.title)
    fun detail(lesson: Lesson) = resolve(lesson.description)
    fun step(step: Maneuver) = resolve(step.instruction)
    fun starRules() = t(TextKey.label_3_stars_no_contacts_2_stars_one_contact_1)
    fun starHelp() = t(TextKey.hints_pace_and_direction_changes_do_not_lower_your)
    fun starReason(contacts: Int) = if(contacts == 0) t(TextKey.no_contacts_great_parking)
        else q(QuantityKey.contact_reason, contacts, contacts)
}

/** Explicit locales exist for resource tests and image exports; the app uses rememberSystemCopy. */
internal fun localizedCopy(language: String): Copy = Copy(nativeLocalizer(language))

internal fun LocalizedText.mirrored(): LocalizedText = when(this) {
    is TextKey -> mirroredInstruction(this)
    is LiteralText -> this
    is PlannedInstruction -> copy(degrees = -degrees)
}
