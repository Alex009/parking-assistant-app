package ru.alex009.apps.parking.assistant

import kotlin.test.*

class LocalizationTests {
    @Test fun supportedSystemTagsHaveEnglishFallbackAndIndonesianAlias() {
        assertEquals(12, SUPPORTED_LANGUAGES.size)
        for (tag in listOf("es-MX", "es_ES")) assertEquals("es", supportedLanguage(tag))
        assertEquals("zh", supportedLanguage("zh-Hans-CN"))
        assertEquals("pt", supportedLanguage("pt-BR"))
        assertEquals("id", supportedLanguage("in-ID"))
        for (tag in listOf("tr-TR", "he-IL", "zz", "")) assertEquals("en", supportedLanguage(tag))
    }
    @Test fun mirroredInstructionsAreInvolutionsWithoutEditingTranslatedWords() {
        for (key in TextKey.entries) assertEquals(key, key.mirrored().mirrored())
        assertEquals(TextKey.reverse_slowly_with_the_wheel_fully_left,
            TextKey.reverse_slowly_with_the_wheel_fully_right.mirrored())
        assertEquals(PlannedInstruction(true, 270), PlannedInstruction(true, -270).mirrored())
        assertEquals(LiteralText("Left Bank / Правый берег"), LiteralText("Left Bank / Правый берег").mirrored())
        for (lesson in lessons()) {
            assertEquals(lesson.steps, lesson.mirrored().mirrored().steps)
            assertEquals(lesson.title, lesson.mirrored().title)
        }
    }
}
