package ru.alex009.apps.parking.assistant

import kotlin.io.encoding.*
import kotlin.math.*
import kotlin.random.Random
import kotlin.test.*

@OptIn(ExperimentalEncodingApi::class)
class ParkingLinkTests {
    @Test fun presetsAndAThousandGeneratedLayoutsRoundTripExactly() {
        val drafts = (0..2).map { ParkingDraft.preset(it) } + (0 until 1000).map { index ->
            campaignLesson(index).let { ParkingDraft(it.vehicle, it.initial, it.goal.pose, it.goal.width, it.goal.length, it.barriers) }
        }
        drafts.forEachIndexed { index, draft ->
            val shared = SharedParking("У дома $index", draft)
            val link = ParkingLinks.encode(shared)
            assertEquals(ParkingLinkResult.Valid(shared), ParkingLinks.decode(link), "layout $index")
            assertTrue(link.length <= ParkingLinks.MAX_LENGTH); assertFalse(link.contains('='))
        }
    }
    @Test fun arbitraryFloatBitsUnicodeAndTwentyCustomObstaclesArePreserved() {
        val random = Random(1977)
        repeat(150) { index ->
            fun coordinate() = random.nextFloat() * 120f - 60f
            fun angle() = random.nextFloat() * 2f * PI.toFloat() - PI.toFloat()
            val draft = ParkingDraft.preset(0).copy(
                initial = Pose(if (index == 0) -0.0f else coordinate(), coordinate(), angle()),
                target = Pose(coordinate(), coordinate(), angle()),
                targetWidth = 2.6f + random.nextFloat() * 5f, targetLength = 5.5f + random.nextFloat() * 6f,
                barriers = List(20) { Barrier(coordinate(), coordinate(), .2f + random.nextFloat() * 18f,
                    .2f + random.nextFloat() * 24f, random.nextBoolean(), angle()) })
            val shared = SharedParking("駐車場 🚘 | Гараж\n№$index", draft)
            val restored = assertIs<ParkingLinkResult.Valid>(ParkingLinks.decode(ParkingLinks.encode(shared))).parking
            assertEquals(shared.name, restored.name)
            assertEquals(draft.encode(), restored.draft.encode(), "Every Float must retain its exact bits")
        }
    }
    @Test fun everySingleBitErrorAndTruncatedLinkIsRejected() {
        val link = ParkingLinks.encode(SharedParking("Home", ParkingDraft.preset(0)))
        val token = link.removePrefix(ParkingLinks.PREFIX)
        val original = Base64.UrlSafe.decode(token.padEnd((token.length + 3) / 4 * 4, '='))
        for (i in original.indices) for (bit in 0..7) {
            val changed = original.copyOf(); changed[i] = (changed[i].toInt() xor (1 shl bit)).toByte()
            assertEquals(ParkingLinkResult.Invalid, ParkingLinks.decode(ParkingLinks.PREFIX + Base64.UrlSafe.encode(changed).trimEnd('=')))
        }
        for (length in 0 until link.length) assertFalse(ParkingLinks.decode(link.take(length)) is ParkingLinkResult.Valid)
        for (bad in listOf("https://example.com/p/test", "parkingcoach://other/test", link + "=", link + "?x=1",
            link + "#suffix", ParkingLinks.PREFIX + "A", ParkingLinks.PREFIX + "a".repeat(5000)))
            assertEquals(ParkingLinkResult.Invalid, ParkingLinks.decode(bad))
    }
    @Test fun namesUseAllThreeAlphabetsAndCommonLayoutsAreSubstantiallySmaller() {
        for (name in listOf("Home", "У дома", "Ёжик", "東京 🚙", "Гараж\n№1 | двор", "Я".repeat(80))) {
            val shared = SharedParking(name, ParkingDraft.preset(0))
            val link = ParkingLinks.encode(shared)
            assertEquals(ParkingLinkResult.Valid(shared), ParkingLinks.decode("  $link\n"))
            val oldBytes = "$name|${shared.draft.encode()}".encodeToByteArray().size
            assertTrue(link.length < ParkingLinks.PREFIX.length + ceil(oldBytes * 4.0 / 3).toInt() * .65, "$name: ${link.length}")
        }
        assertFailsWith<IllegalArgumentException> { ParkingLinks.encode(SharedParking(" ", ParkingDraft.preset(0))) }
        assertFailsWith<IllegalArgumentException> { ParkingLinks.encode(SharedParking("a".repeat(81), ParkingDraft.preset(0))) }
    }
    @Test fun importingDoesNotReuseSenderIdsOrOverwriteExistingLayouts() {
        val original = SavedParking(99, "У дома", ParkingDraft.preset(0))
        val shared = assertIs<ParkingLinkResult.Valid>(ParkingLinks.decode(ParkingLinks.encode(original))).parking
        val local = ParkingLibrary().save("У дома", ParkingDraft.preset(1))
        assertNull(local.findShared(shared))
        val imported = local.save(shared.name, shared.draft)
        assertEquals(2, imported.entries.size); assertEquals(2L, imported.entries.first().id)
        assertEquals(local.entries.single(), imported.entries.last())
        assertEquals(imported.entries.first(), imported.findShared(shared))
    }
    @Test fun randomUntrustedInputsHaveBoundedFailure() {
        val random = Random(1)
        repeat(1000) {
            val bytes = random.nextBytes(random.nextInt(1, 150))
            assertFalse(ParkingLinks.decode(ParkingLinks.PREFIX + Base64.UrlSafe.encode(bytes).trimEnd('=')) is ParkingLinkResult.Valid)
        }
    }
    @Test fun versionOneWireFixtureIsStableAndFutureVersionHasADistinctResult() {
        val fixture = "parkingcoach://p/INaEnoWGjAaFhoWxBoWmjAaMHoWehYEHhPzUwB8AacZzoIqBZ3P8kP25DUkCAACJF_v4zMzhNwCwIw"
        val shared = SharedParking("Гараж друга 🚘", ParkingDraft.preset(2))
        assertEquals(ParkingLinkResult.Valid(shared), ParkingLinks.decode(fixture))
        assertEquals(fixture, ParkingLinks.encode(shared))
        // Version changed to 2; CRC independently regenerated with Python binascii.crc_hqx.
        assertEquals(ParkingLinkResult.Unsupported, ParkingLinks.decode("parkingcoach://p/QNaEnoWGjAaFhoWxBoWmjAaMHoWehYEHhPzUwB8AacZzoIqBZ3P8kP25DUkCAACJF_v4zMzhNwBqOg"))
        assertFailsWith<IllegalArgumentException> { ParkingLinks.encode(SharedParking("bad\uD800", ParkingDraft.preset(0))) }
        val d = ParkingDraft.preset(0)
        assertFailsWith<IllegalArgumentException> { ParkingLinks.encode(SharedParking("Too many", d.copy(barriers = List(21) { d.barriers.first() }))) }
    }
    @Test fun aRepeatedLinkIsANewRequestAndStaleDismissCannotConsumeIt() {
        ParkingLinkInbox.receive("same"); val first = ParkingLinkInbox.pending!!
        ParkingLinkInbox.receive("same"); val second = ParkingLinkInbox.pending!!
        assertTrue(second.sequence > first.sequence)
        ParkingLinkInbox.dismiss(first.sequence); assertEquals(second, ParkingLinkInbox.pending)
        ParkingLinkInbox.dismiss(second.sequence); assertNull(ParkingLinkInbox.pending)
    }
}
