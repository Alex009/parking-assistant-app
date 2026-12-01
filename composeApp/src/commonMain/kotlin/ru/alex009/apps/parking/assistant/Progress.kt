package ru.alex009.apps.parking.assistant

expect fun readPreference(key: String): String?
expect fun writePreference(key: String, value: String)
expect fun localDay(offset: Int = 0): String
expect fun systemLanguage(): String

data class LearningProgress(
    val best: Map<String, Int> = emptyMap(), val days: Set<String> = emptySet(),
    val practices: Int = 0, val lastLesson: String? = null, val celebratedChapter: Int = 0,
) {
    val completed: Int get() = lessons().count { (best[it.id] ?: 0) > 0 }
    val routeCompleted: Int get() = best.count { campaignIndex(it.key) != null && it.value > 0 }
    val routeStars: Int get() = best.filterKeys { campaignIndex(it) != null }.values.sum()
    val xp: Int get() = best.filterKeys { !it.startsWith("custom") }.values.sumOf { it * 30 }
    val chapter: Int get() {
        var c = 0
        while ((0 until CHAPTER_SIZE).all { (best["route1-${c * CHAPTER_SIZE + it}"] ?: 0) > 0 }) c++
        return c
    }
    val nextRoute: Int get() = (chapter * CHAPTER_SIZE until (chapter + 1) * CHAPTER_SIZE)
        .first { (best["route1-$it"] ?: 0) == 0 }
    fun record(lesson: Lesson, stars: Int, day: String): LearningProgress = copy(
        best = if (lesson.custom) best else best + (lesson.id to maxOf(best[lesson.id] ?: 0, stars.coerceIn(1, 3))),
        days = days + day, practices = practices + 1, lastLesson = lesson.id)
    fun encode(): String = listOf("3", practices.toString(), lastLesson.orEmpty(), days.sorted().joinToString(","),
        best.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }, celebratedChapter.toString()).joinToString("|")
    companion object {
        fun decode(raw: String?): LearningProgress = try {
            val parts = raw.orEmpty().split('|')
            if (parts.size !in 5..6 || parts[0] !in listOf("1", "2", "3")) LearningProgress() else LearningProgress(
                best = parts[4].split(',').mapNotNull { item ->
                    val pair = item.split(':'); val stars = pair.getOrNull(1)?.toIntOrNull()
                    // Previously two stars meant a contact-free park with hints.
                    // Upgrade those once; new two-star results mean one contact.
                    if (pair.size == 2 && stars != null && stars in 1..3) pair[0] to
                        (if (parts[0] != "3" && stars == 2) 3 else stars) else null
                }.toMap(), days = parts[3].split(',').filter { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }.toSet(),
                practices = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0,
                lastLesson = parts[2].takeIf { it.isNotEmpty() }, celebratedChapter = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(0) ?: 0)
        } catch (_: Exception) { LearningProgress() }
    }
}

data class Copy(val language: String) {
    val ru get() = language == "ru"
    fun t(en: String, ru: String) = if (this.ru) ru else en
    fun title(lesson: Lesson) = t(lesson.en, lesson.ru)
    fun detail(lesson: Lesson) = t(lesson.detailEn, lesson.detailRu)
    fun step(step: Maneuver) = t(step.en, step.ru)
    fun starRules() = t("3 stars — no contacts\n2 stars — one contact\n1 star — two or more contacts",
        "3 звезды — без касаний\n2 звезды — одно касание\n1 звезда — два касания и больше")
    fun starHelp() = t("Hints, pace and direction changes do not lower your rating.",
        "Подсказки, скорость и смены направления не снижают оценку.")
    fun starReason(contacts: Int) = when (contacts) {
        0 -> t("No contacts. Great parking!", "Без касаний. Отличная парковка!")
        1 -> t("One contact. Park without contacts to earn all 3 stars.", "Одно касание. Припаркуйся без касаний, чтобы получить все 3 звезды.")
        else -> t("$contacts contacts. Park without contacts to earn all 3 stars.", "Касаний: $contacts. Припаркуйся без касаний, чтобы получить все 3 звезды.")
    }
}
