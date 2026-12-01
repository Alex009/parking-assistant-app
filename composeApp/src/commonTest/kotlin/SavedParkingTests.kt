package ru.alex009.apps.parking.assistant

import kotlin.test.*

class SavedParkingTests {
    @Test fun multipleNamedLayoutsRoundTripWithoutLosingGeometryOrUnicode() {
        val first = ParkingDraft.preset(0)
        val second = ParkingDraft.preset(1).let { it.copy(vehicle = it.vehicle.copy(maxHandwheelAngle = 450f),
            barriers = it.barriers + Barrier(8f, -9f, .4f, 4f, angle = radians(35f))) }
        val library = ParkingLibrary().save("Двор | №1 🚘", first).save("Гараж\nза домом", second)
        val restored = ParkingLibrary.decode(library.encode())
        assertEquals(library, restored)
        assertEquals(second, restored.entries[0].draft); assertEquals(first, restored.entries[1].draft)
        assertEquals("Гараж\nза домом", restored.entries[0].name)
    }
    @Test fun updatingAndSavingACopyHaveDifferentStableIdentities() {
        val original = ParkingDraft.preset(0)
        val first = ParkingLibrary().save("Дома", original)
        val id = first.entries.single().id
        val changed = original.copy(initial = advance(original.initial, .5f, 0f))
        val updated = first.save("  Двор  ", changed, id)
        assertEquals(id, updated.entries.single().id); assertEquals("Двор", updated.entries.single().name)
        assertEquals(changed, updated.entries.single().draft); assertEquals(original, first.entries.single().draft)
        val copied = updated.save("Двор", original)
        assertEquals(2, copied.entries.size); assertNotEquals(id, copied.entries.first().id)
        assertEquals(changed, copied.entries.last().draft)
        val afterDeletion = copied.remove(id).save("Гараж", ParkingDraft.preset(1))
        assertEquals(2, afterDeletion.entries.size); assertTrue(afterDeletion.entries.first().id > copied.entries.first().id)
        assertEquals(afterDeletion, ParkingLibrary.decode(afterDeletion.encode()))
    }
    @Test fun invalidPayloadDoesNotHideOtherSavedParkingsAndCounterCannotReuseAnId() {
        fun field(s: String) = "${s.length}:$s"
        val valid = ParkingDraft.preset(0)
        val raw = "1\n" + listOf("1", "2", "1", "Broken", "bad draft", "2", "Valid", valid.encode()).joinToString("") { field(it) }
        val library = ParkingLibrary.decode(raw)
        assertEquals(listOf(SavedParking(2, "Valid", valid)), library.entries)
        assertEquals(3L, library.save("Next", valid).entries.first().id)
        for (invalid in listOf(null, "", "2\n", "1\n-1:a", raw.dropLast(2))) assertEquals(ParkingLibrary(), ParkingLibrary.decode(invalid))
    }
    @Test fun savedPracticeUsesTheNamedLayoutWithoutAwardingCampaignProgress() {
        val saved = ParkingLibrary().save("Мой гараж", ParkingDraft.preset(1)).entries.single()
        val lesson = saved.lesson()
        assertTrue(lesson.custom); assertEquals("Мой гараж", Copy("ru").title(lesson)); assertEquals("Мой гараж", Copy("en").title(lesson))
        assertEquals(saved.draft.initial, lesson.initial); assertEquals(saved.draft.vehicle, lesson.vehicle)
        assertEquals(saved.draft.barriers, lesson.barriers); assertTrue(LearningProgress().record(lesson, 3, "2026-12-01").best.isEmpty())
    }
    @Test fun unfinishedLayoutsCanBeSavedAndEmptyNamesAreRejected() {
        val draft = ParkingDraft.preset(0).let { it.copy(initial = it.target) }
        assertEquals("already-parked", draft.problem())
        assertEquals(draft, ParkingLibrary.decode(ParkingLibrary().save("Доработать", draft).encode()).entries.single().draft)
        assertFailsWith<IllegalArgumentException> { ParkingLibrary().save("  ", draft) }
        assertFailsWith<IllegalArgumentException> { ParkingLibrary().save("a".repeat(81), draft) }
    }
}
