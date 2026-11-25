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
    fun encode(): String = listOf("2", practices.toString(), lastLesson.orEmpty(), days.sorted().joinToString(","),
        best.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }, celebratedChapter.toString()).joinToString("|")
    companion object {
        fun decode(raw: String?): LearningProgress = try {
            val parts = raw.orEmpty().split('|')
            if (parts.size !in 5..6 || parts[0] !in listOf("1", "2")) LearningProgress() else LearningProgress(
                best = parts[4].split(',').mapNotNull { item ->
                    val pair = item.split(':'); val stars = pair.getOrNull(1)?.toIntOrNull()
                    if (pair.size == 2 && stars != null && stars in 1..3) pair[0] to stars else null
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
}
