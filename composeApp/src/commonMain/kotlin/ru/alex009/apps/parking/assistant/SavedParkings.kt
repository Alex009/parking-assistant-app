package ru.alex009.apps.parking.assistant

data class SavedParking(val id: Long, val name: String, val draft: ParkingDraft) {
    fun lesson(steps: List<Maneuver> = emptyList()): Lesson = draft.lesson(steps).copy(
        id = "custom-$id", title = LiteralText(name))
}

/** Explicitly saved layouts are independent of the automatically retained working draft. */
data class ParkingLibrary(val entries: List<SavedParking> = emptyList(), val nextId: Long = 1) {
    fun save(name: String, draft: ParkingDraft, id: Long? = null): ParkingLibrary {
        val title = name.trim()
        require(title.isNotEmpty() && title.length <= 80)
        val existing = entries.firstOrNull { it.id == id }
        val entry = SavedParking(existing?.id ?: nextId, title, draft)
        return ParkingLibrary(listOf(entry) + entries.filterNot { it.id == entry.id },
            if (existing == null) nextId + 1 else nextId)
    }

    fun remove(id: Long): ParkingLibrary = copy(entries = entries.filterNot { it.id == id })

    // Length-prefixed fields preserve names containing Unicode, line breaks or draft delimiters.
    fun encode(): String = buildString {
        append("1\n")
        fun field(value: String) { append(value.length); append(':'); append(value) }
        field(nextId.toString()); field(entries.size.toString())
        entries.forEach { field(it.id.toString()); field(it.name); field(it.draft.encode()) }
    }

    companion object {
        fun decode(raw: String?): ParkingLibrary = try {
            require(raw != null && raw.startsWith("1\n"))
            var cursor = 2
            fun field(): String {
                val colon = raw.indexOf(':', cursor)
                require(colon >= cursor)
                val length = raw.substring(cursor, colon).toInt()
                cursor = colon + 1
                require(length >= 0 && length <= raw.length - cursor)
                return raw.substring(cursor, cursor + length).also { cursor += length }
            }
            val next = field().toLong(); val count = field().toInt()
            require(next in 1 until Long.MAX_VALUE && count >= 0 && count <= (raw.length - cursor) / 6)
            val entries = mutableListOf<SavedParking>(); val ids = mutableSetOf<Long>()
            repeat(count) {
                val id = field().toLongOrNull(); val name = field().trim(); val draft = ParkingDraft.decode(field())
                if (id != null && id in 1 until Long.MAX_VALUE && name.isNotEmpty() && name.length <= 80 && draft != null && ids.add(id))
                    entries += SavedParking(id, name, draft)
            }
            require(cursor == raw.length)
            ParkingLibrary(entries, maxOf(next, (entries.maxOfOrNull { it.id } ?: 0) + 1))
        } catch (_: Exception) { ParkingLibrary() }
    }
}
