package ru.alex009.apps.parking.assistant

import androidx.compose.runtime.*
import kotlin.io.encoding.*
import kotlin.math.*

data class SharedParking(val name: String, val draft: ParkingDraft)
sealed interface ParkingLinkResult {
    data class Valid(val parking: SharedParking) : ParkingLinkResult
    data object Invalid : ParkingLinkResult
    data object Unsupported : ParkingLinkResult
}

/** Versioned, lossless bit stream. Local IDs, routes and progress never leave the device. */
@OptIn(ExperimentalEncodingApi::class)
object ParkingLinks {
    const val PREFIX = "parkingcoach://p/"
    const val MAX_LENGTH = 2048
    private val scales = intArrayOf(1, 10, 100, 1000)
    private class NewVersion : Exception()

    fun encode(parking: SavedParking): String = encode(SharedParking(parking.name, parking.draft))
    fun encode(parking: SharedParking): String {
        require(parking.name.isNotBlank() && parking.name == parking.name.trim() && parking.name.length <= 80)
        require(ParkingDraft.decode(parking.draft.encode()) == parking.draft)
        val out = BitsOut()
        out.bits(1, 3)
        val name = parking.name
        val mode = when { name.all { it.code < 128 } -> 1; name.all { it.code < 128 || it.code in 0x400..0x47f } -> 2; else -> 0 }
        out.bits(mode, 2)
        if (mode == 0) {
            val bytes = name.encodeToByteArray(); require(bytes.decodeToString(throwOnInvalidSequence = true) == name); out.uint(bytes.size)
            bytes.forEach { out.bits(it.toInt() and 255, 8) }
        } else {
            out.uint(name.length)
            name.forEach { out.bits(if (it.code < 128) it.code else it.code - 0x380, if (mode == 1) 7 else 8) }
        }
        val d = parking.draft; val v = d.vehicle
        floatArrayOf(v.width, v.length, v.wheelbase, v.rearOverhang, v.maxRoadWheelAngle, v.maxHandwheelAngle)
            .zip(floatArrayOf(1.8f, 4.4f, 2.6f, .8f, 35f, 540f)).forEach { (value, default) -> out.number(value, default) }
        out.pose(d.initial, Pose(0f, 0f)); out.pose(d.target, d.initial)
        out.number(d.targetWidth, 2.6f); out.number(d.targetLength, 5.5f)
        out.bits(d.barriers.size, 5)
        var previous = Barrier(d.initial.x, d.initial.y, 1.8f, 4.4f, true)
        d.barriers.forEach { b ->
            val kind = when { b.car && b.width == 1.8f && b.height == 4.4f -> 0
                !b.car && b.width == .45f && b.height == .45f -> 1
                !b.car && b.width == .25f && b.height == 5f -> 2; else -> 3 }
            out.bits(kind, 2); out.number(b.x, previous.x); out.number(b.y, previous.y); out.number(b.angle, previous.angle)
            if (kind == 3) { out.bits(if (b.car) 1 else 0, 1); out.number(b.width, previous.width); out.number(b.height, previous.height) }
            previous = b
        }
        val payload = out.finish(); val crc = checksum(payload)
        val bytes = payload + byteArrayOf((crc ushr 8).toByte(), crc.toByte())
        return (PREFIX + Base64.UrlSafe.encode(bytes).trimEnd('=')).also { require(it.length <= MAX_LENGTH) }
    }

    fun decode(link: String): ParkingLinkResult = try {
        val text = link.trim()
        require(text.length <= MAX_LENGTH && text.startsWith(PREFIX, ignoreCase = true))
        val token = text.substring(PREFIX.length)
        require(token.isNotEmpty() && token.length % 4 != 1 && token.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' })
        val bytes = Base64.UrlSafe.decode(token.padEnd((token.length + 3) / 4 * 4, '='))
        require(bytes.size >= 5 && Base64.UrlSafe.encode(bytes).trimEnd('=') == token)
        val payload = bytes.copyOf(bytes.size - 2)
        require(checksum(payload) == ((bytes[bytes.size - 2].toInt() and 255) shl 8 or (bytes.last().toInt() and 255)))
        val input = BitsIn(payload)
        if (input.bits(3) != 1) throw NewVersion()
        val mode = input.bits(2); val length = input.uint()
        require(mode in 0..2 && length in 1..if (mode == 0) 320 else 80)
        val name = if (mode == 0) ByteArray(length) { input.bits(8).toByte() }.decodeToString(throwOnInvalidSequence = true)
        else buildString { repeat(length) { val c = input.bits(if (mode == 1) 7 else 8); append((if (mode == 2 && c >= 128) c + 0x380 else c).toChar()) } }
        require(name.isNotBlank() && name == name.trim() && name.length <= 80)
        val v = floatArrayOf(1.8f, 4.4f, 2.6f, .8f, 35f, 540f).map { input.number(it) }
        val vehicle = Vehicle(v[0], v[1], v[2], v[3], v[4], v[5])
        val initial = input.pose(Pose(0f, 0f)); val target = input.pose(initial)
        val width = input.number(2.6f); val lengthMetres = input.number(5.5f)
        val count = input.bits(5); require(count <= 20)
        var previous = Barrier(initial.x, initial.y, 1.8f, 4.4f, true)
        val barriers = List(count) {
            val kind = input.bits(2); val x = input.number(previous.x); val y = input.number(previous.y); val angle = input.number(previous.angle)
            val car = if (kind == 3) input.bits(1) == 1 else kind == 0
            val w = when (kind) { 0 -> 1.8f; 1 -> .45f; 2 -> .25f; else -> input.number(previous.width) }
            val h = when (kind) { 0 -> 4.4f; 1 -> .45f; 2 -> 5f; else -> input.number(previous.height) }
            Barrier(x, y, w, h, car, angle).also { previous = it }
        }
        input.end()
        val draft = ParkingDraft(vehicle, initial, target, width, lengthMetres, barriers)
        require(ParkingDraft.decode(draft.encode()) == draft)
        ParkingLinkResult.Valid(SharedParking(name, draft))
    } catch (_: NewVersion) { ParkingLinkResult.Unsupported }
      catch (_: Exception) { ParkingLinkResult.Invalid }

    private fun checksum(bytes: ByteArray): Int {
        var crc = 0xffff
        bytes.forEach { b ->
            crc = crc xor ((b.toInt() and 255) shl 8)
            repeat(8) { crc = ((crc shl 1) xor if (crc and 0x8000 != 0) 0x1021 else 0) and 0xffff }
        }
        return crc
    }
    private fun varBits(value: Int): Int { var v = value; var n = 8; while (v ushr 7 != 0) { n += 8; v = v ushr 7 }; return n }
    private fun zigzag(value: Int) = (value shl 1) xor (value shr 31)
    private data class Decimal(val value: Int, val scale: Int, val relative: Boolean, val cost: Int)

    private class BitsOut {
        val bytes = mutableListOf<Byte>(); var partial = 0; var used = 0
        fun bits(value: Int, count: Int) { for (i in count - 1 downTo 0) { partial = partial shl 1 or (value ushr i and 1); used++; if (used == 8) { bytes += partial.toByte(); partial = 0; used = 0 } } }
        fun uint(value: Int) { var v = value; do { val next = v ushr 7; bits((v and 127) or if (next != 0) 128 else 0, 8); v = next } while (v != 0) }
        fun pose(p: Pose, default: Pose) { number(p.x, default.x); number(p.y, default.y); number(p.heading, default.heading) }
        fun number(value: Float, default: Float) {
            val xor = value.toRawBits() xor default.toRawBits()
            if (xor == 0) { bits(0, 1); return }
            val leading = xor.countLeadingZeroBits(); val width = 32 - leading - xor.countTrailingZeroBits()
            var decimal: Decimal? = null
            for (relative in listOf(false, true)) for (i in scales.indices) {
                val source = if (relative) value - default else value
                val q = (source.toDouble() * scales[i]).roundToInt()
                val rebuilt = q.toFloat() / scales[i] + if (relative) default else 0f
                val cost = 5 + varBits(zigzag(q))
                if (rebuilt.toRawBits() == value.toRawBits() && cost < (decimal?.cost ?: Int.MAX_VALUE)) decimal = Decimal(q, i, relative, cost)
            }
            val d = decimal
            if (d != null && d.cost <= minOf(35, 13 + width)) {
                bits(2, 2); bits(d.scale, 2); bits(if (d.relative) 1 else 0, 1); uint(zigzag(d.value))
            } else if (width < 22) {
                bits(6, 3); bits(leading, 5); bits(width - 1, 5); bits(xor ushr (32 - leading - width), width)
            } else { bits(7, 3); bits(value.toRawBits(), 32) }
        }
        fun finish(): ByteArray { if (used != 0) { bytes += (partial shl (8 - used)).toByte(); used = 0 }; return bytes.toByteArray() }
    }
    private class BitsIn(val bytes: ByteArray) {
        var position = 0
        fun bits(count: Int): Int { require(count in 0..32 && position + count <= bytes.size * 8); var v = 0; repeat(count) { v = v shl 1 or (bytes[position / 8].toInt() ushr (7 - position % 8) and 1); position++ }; return v }
        fun uint(): Int {
            var result = 0
            repeat(5) { i ->
                val b = bits(8); require(i != 4 || b <= 15)
                result = result or ((b and 127) shl (i * 7))
                if (b and 128 == 0) { require(i == 0 || b != 0); return result }
            }
            error("varint")
        }
        fun number(default: Float): Float {
            val result = if (bits(1) == 0) default else if (bits(1) == 0) {
                val scale = scales[bits(2)]; val relative = bits(1) == 1; val q = uint(); val signed = (q ushr 1) xor -(q and 1)
                signed.toFloat() / scale + if (relative) default else 0f
            } else if (bits(1) == 0) {
                val leading = bits(5); val width = bits(5) + 1; require(leading + width <= 32)
                Float.fromBits(default.toRawBits() xor (bits(width) shl (32 - leading - width)))
            } else Float.fromBits(bits(32))
            require(result.isFinite() && abs(result) < 1000f)
            return result
        }
        fun pose(default: Pose) = Pose(number(default.x), number(default.y), number(default.heading))
        fun end() { val remaining = bytes.size * 8 - position; require(remaining in 0..7 && bits(remaining) == 0) }
    }
}

data class PendingParkingLink(val sequence: Long, val value: String)
object ParkingLinkInbox {
    var pending by mutableStateOf<PendingParkingLink?>(null)
        private set
    private var sequence = 0L
    fun receive(value: String) { pending = PendingParkingLink(++sequence, value.take(ParkingLinks.MAX_LENGTH + 1)) }
    fun dismiss(sequence: Long? = null) { if (sequence == null || pending?.sequence == sequence) pending = null }
}

fun ParkingLibrary.findShared(parking: SharedParking): SavedParking? = entries.firstOrNull { it.name == parking.name && it.draft == parking.draft }
expect fun shareParkingLink(link: String)
