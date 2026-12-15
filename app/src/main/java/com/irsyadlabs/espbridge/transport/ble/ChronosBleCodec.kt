package com.irsyadlabs.espbridge.transport.ble

import android.os.Build
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface ChronosIncomingPacket {
    data class WatchInfo(val version: String) : ChronosIncomingPacket
    data class EspProperties(val summary: String) : ChronosIncomingPacket
    data class WatchBattery(val level: Int, val charging: Boolean) : ChronosIncomingPacket
    data class MusicControl(val action: Int) : ChronosIncomingPacket
    data class VolumeLevel(val level: Int) : ChronosIncomingPacket
    data class FindPhone(val active: Boolean) : ChronosIncomingPacket
    data object CapturePhoto : ChronosIncomingPacket
    data object SyncRequested : ChronosIncomingPacket
}

/**
 * Binary packet encoder/decoder compatible with ChronosESP32 (0xAB / 0xEA framing).
 */
object ChronosBleCodec {
    private const val MAX_PACKET_BYTES = 512
    private const val FIRST_CHUNK_BYTES = 20
    private const val NEXT_CHUNK_PAYLOAD_BYTES = 19

    fun buildHandshakePackets(appVersionName: String, appVersionCode: Int): List<ByteArray> {
        val packets = mutableListOf<ByteArray>()

        // 0xCC: Enable chunked transfer on ChronosESP32
        packets += byteArrayOf(0xAB.toByte(), 0x00, 0x03, 0xFE.toByte(), 0xCC.toByte(), 0x01)

        // 0xCA: App version code & name (triggers _sendESP = true on ChronosESP32)
        val versionBytes = appVersionName.toByteArray(Charsets.UTF_8).takeBytes(32)
        val appPayload = ByteArrayOutputStream().apply {
            write(0x80)
            write((appVersionCode shr 8) and 0xFF)
            write(appVersionCode and 0xFF)
            write(versionBytes)
        }.toByteArray()
        packets += buildAbPacket(0xFE.toByte(), 0xCA.toByte(), appPayload)

        // 0xCB: Android SDK, manufacturer, model
        val mfg = (Build.MANUFACTURER ?: "Android").toByteArray(Charsets.UTF_8).takeBytes(32)
        val model = (Build.MODEL ?: "Phone").toByteArray(Charsets.UTF_8).takeBytes(48)
        val phonePayload = ByteArrayOutputStream().apply {
            write(0x80)
            write((Build.VERSION.SDK_INT shr 8) and 0xFF)
            write(Build.VERSION.SDK_INT and 0xFF)
            write(mfg)
            write(0x00)
            write(model)
        }.toByteArray()
        packets += buildAbPacket(0xFE.toByte(), 0xCB.toByte(), phonePayload)

        // 0x7C: 24-hour clock format (0x00 = 24h)
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x7C, 0x80.toByte(), 0x00
        )

        return packets
    }

    fun encodeFromBridge(type: PacketType, jsonPayload: String): List<ByteArray> {
        val json = runCatching { JSONObject(jsonPayload) }.getOrNull() ?: JSONObject()
        return when (type) {
            PacketType.TIME_SYNC -> listOf(encodeTimeSync(json))
            PacketType.PHONE_STATUS -> listOf(encodePhoneBattery(json))
            PacketType.WEATHER -> encodeWeather(json)
            PacketType.NOTIFICATION -> encodeNotification(json)?.let(::listOf) ?: emptyList()
            PacketType.NAVIGATION -> listOf(encodeNavigation(json))
            PacketType.LOCATION -> encodeLocation(json)?.let(::listOf) ?: emptyList()
            PacketType.SYNC_BEGIN,
            PacketType.SYNC_END,
            PacketType.NETWORK_STATUS -> emptyList()
            else -> emptyList()
        }
    }

    fun chunkPacket(packet: ByteArray): List<ByteArray> {
        if (packet.size <= FIRST_CHUNK_BYTES) return listOf(packet)
        val frames = mutableListOf<ByteArray>()
        frames += packet.copyOfRange(0, FIRST_CHUNK_BYTES)
        var offset = FIRST_CHUNK_BYTES
        var seq = 0
        while (offset < packet.size) {
            val count = minOf(NEXT_CHUNK_PAYLOAD_BYTES, packet.size - offset)
            val chunk = ByteArray(1 + count)
            chunk[0] = (seq and 0xFF).toByte()
            System.arraycopy(packet, offset, chunk, 1, count)
            frames += chunk
            offset += count
            seq += 1
        }
        return frames
    }

    private fun encodeTimeSync(json: JSONObject): ByteArray {
        val epoch = json.optLong("epochSeconds", Instant.now().epochSecond)
        val zoneId = json.optString("timezone").takeIf { it.isNotBlank() }?.let {
            runCatching { ZoneId.of(it) }.getOrNull()
        } ?: ZoneId.systemDefault()
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochSecond(epoch), zoneId)
        val year = zdt.year
        return byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x0B,
            0xFF.toByte(),
            0x93.toByte(),
            0x80.toByte(),
            0x00,
            ((year shr 8) and 0xFF).toByte(),
            (year and 0xFF).toByte(),
            zdt.monthValue.toByte(),
            zdt.dayOfMonth.toByte(),
            zdt.hour.toByte(),
            zdt.minute.toByte(),
            zdt.second.toByte()
        )
    }

    private fun encodePhoneBattery(json: JSONObject): ByteArray {
        val level = json.optInt("batteryLevel", 0).coerceIn(0, 100)
        val charging = if (json.optBoolean("charging", false)) 1 else 0
        return byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x05,
            0xFE.toByte(),
            0x91.toByte(),
            0x80.toByte(),
            charging.toByte(),
            level.toByte()
        )
    }

    private fun encodeWeather(json: JSONObject): List<ByteArray> {
        if (!json.has("temperatureC") || json.isNull("temperatureC")) return emptyList()
        val packets = mutableListOf<ByteArray>()

        val city = json.optString("location").trim()
        if (city.isNotEmpty()) {
            val cityBytes = city.toByteArray(Charsets.UTF_8).takeBytes(80)
            val cityPayload = ByteArrayOutputStream().apply {
                write(0x01)
                write(0x00)
                write(cityBytes)
            }.toByteArray()
            packets += buildEaPacket(0xFE.toByte(), 0x7E, cityPayload)
        }

        val temp = json.optDouble("temperatureC", 0.0).roundToInt()
        val icon = mapWeatherIcon(json.optString("condition"))
        val signBit = if (temp < 0) 1 else 0
        val absTemp = abs(temp).coerceAtMost(127)
        val byte6 = ((icon and 0x0F) shl 4) or signBit

        packets += byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x05,
            0xFF.toByte(),
            0x7E,
            0x80.toByte(),
            byte6.toByte(),
            absTemp.toByte()
        )
        return packets
    }

    private fun encodeNotification(json: JSONObject): ByteArray? {
        val sourceApp = json.optString("sourceApp").trim()
        val primary = json.optString("primaryText").trim()
        val secondary = json.optString("secondaryText").trim()
        val tertiary = json.optString("tertiaryText").trim()
        if (primary.isEmpty() && secondary.isEmpty()) return null

        val icon = mapNotificationIcon(sourceApp)
        val title = primary.ifBlank { sourceApp.ifBlank { "Notification" } }
        val body = listOf(secondary, tertiary).filter { it.isNotBlank() }.joinToString(" • ")
        val formatted = if (body.isNotBlank()) "$title: $body" else "$sourceApp: $title"
        val messageBytes = formatted.toByteArray(Charsets.UTF_8).takeBytes(240)

        val payload = ByteArrayOutputStream().apply {
            write(0x80)
            write(icon)
            write(0x02) // state == 0x02 stores and notifies on ChronosESP32
            write(messageBytes)
        }.toByteArray()
        return buildAbPacket(0xFF.toByte(), 0x72, payload)
    }

    private fun encodeNavigation(json: JSONObject): ByteArray {
        val active = json.optBoolean("active", false)
        if (!active) {
            return byteArrayOf(0xAB.toByte(), 0x00, 0x03, 0xFE.toByte(), 0xEF.toByte(), 0x00)
        }

        val distanceText = json.optString("distanceText").trim()
        val maneuver = json.optString("maneuver").trim()
        val roadName = json.optString("roadName").trim()
        val destDistance = json.optString("destinationDistanceText").trim()
        val time = json.optString("time").trim()

        val title = distanceText.ifBlank { maneuver.ifBlank { "Navigating" } }.toByteArray(Charsets.UTF_8).takeBytes(48)
        val duration = time.ifBlank { "--" }.toByteArray(Charsets.UTF_8).takeBytes(32)
        val distance = destDistance.toByteArray(Charsets.UTF_8).takeBytes(32)
        val eta = time.toByteArray(Charsets.UTF_8).takeBytes(32)
        val directions = roadName.ifBlank { maneuver }.toByteArray(Charsets.UTF_8).takeBytes(96)
        val speed = ByteArray(0)

        val payload = ByteArrayOutputStream().apply {
            write(0x80)
            write(0x00) // hasIcon = false
            write(0x01) // isNavigation = true
            repeat(4) { write(0x00) } // iconCRC
            write(title); write(0x00)
            write(duration); write(0x00)
            write(distance); write(0x00)
            write(eta); write(0x00)
            write(directions); write(0x00)
            write(speed); write(0x00)
        }.toByteArray()
        return buildAbPacket(0xFE.toByte(), 0xEF.toByte(), payload)
    }

    private fun encodeLocation(json: JSONObject): ByteArray? {
        if (json.isNull("latitude") || json.isNull("longitude")) return null
        val lat = json.optDouble("latitude", Double.NaN)
        val lon = json.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null

        val coords = ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(lat.toFloat())
            .putFloat(lon.toFloat())
            .array()
        val body = ByteArrayOutputStream().apply {
            write(coords)
            write(0x00) // city
            write(0x00) // region
        }.toByteArray()
        val payload = ByteArrayOutputStream().apply {
            write(0x00)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return buildEaPacket(0xFE.toByte(), 0x7F, payload)
    }

    private fun buildAbPacket(flag: Byte, cmd: Byte, dataFromIndex5: ByteArray): ByteArray {
        val lenAfterHeader = 2 + dataFromIndex5.size // flag + cmd + dataFromIndex5
        return ByteBuffer.allocate(3 + lenAfterHeader)
            .put(0xAB.toByte())
            .put(((lenAfterHeader shr 8) and 0xFF).toByte())
            .put((lenAfterHeader and 0xFF).toByte())
            .put(flag)
            .put(cmd)
            .put(dataFromIndex5)
            .array()
    }

    private fun buildEaPacket(flag: Byte, cmd: Byte, dataFromIndex5: ByteArray): ByteArray {
        val lenAfterHeader = 2 + dataFromIndex5.size
        return ByteBuffer.allocate(3 + lenAfterHeader)
            .put(0xEA.toByte())
            .put(((lenAfterHeader shr 8) and 0xFF).toByte())
            .put((lenAfterHeader and 0xFF).toByte())
            .put(flag)
            .put(cmd)
            .put(dataFromIndex5)
            .array()
    }

    private fun mapWeatherIcon(condition: String): Int {
        val c = condition.lowercase()
        return when {
            c.contains("thunder") || c.contains("storm") || c.contains("tornado") -> 5
            c.contains("snow") || c.contains("sleet") || c.contains("ice") -> 2
            c.contains("rain") || c.contains("drizzle") || c.contains("shower") -> 3
            c.contains("fog") || c.contains("mist") || c.contains("haze") -> 7
            c.contains("wind") -> 6
            c.contains("partly") || c.contains("few clouds") -> 0
            c.contains("cloud") || c.contains("overcast") -> 4
            c.contains("sun") || c.contains("clear") -> 1
            else -> 0
        }
    }

    private fun mapNotificationIcon(sourceApp: String): Int {
        val s = sourceApp.lowercase()
        return when {
            s.contains("whatsapp business") -> 0x20
            s.contains("whatsapp") -> 0x0A
            s.contains("telegram") -> 0x18
            s.contains("instagram") -> 0x12
            s.contains("messenger") -> 0x11
            s.contains("facebook") -> 0x10
            s.contains("gmail") -> 0x0B
            s.contains("mail") || s.contains("outlook") -> 0x04
            s.contains("twitter") || s == "x" -> 0x0F
            s.contains("line") -> 0x0E
            s.contains("wechat") -> 0x09
            s.contains("viber") -> 0x16
            s.contains("skype") -> 0x08
            s.contains("chronos") || s.contains("xichi") || s.contains("espbridge") -> 0xC0
            else -> 0x03
        }
    }

    private fun ByteArray.takeBytes(maxBytes: Int): ByteArray =
        if (size <= maxBytes) this else copyOfRange(0, maxBytes)

    class Decoder {
        private val buffer = ByteArray(MAX_PACKET_BYTES)
        private var expectedLength = 0

        @Synchronized
        fun reset() {
            expectedLength = 0
        }

        @Synchronized
        fun feed(frame: ByteArray): ChronosIncomingPacket? {
            if (frame.isEmpty()) return null
            val b0 = frame[0].toInt() and 0xFF
            val b3 = if (frame.size > 3) frame[3].toInt() and 0xFF else -1
            if ((b0 == 0xAB || b0 == 0xEA) && (b3 == 0xFE || b3 == 0xFF)) {
                val len = ((frame[1].toInt() and 0xFF) * 256) + (frame[2].toInt() and 0xFF) + 3
                if (len <= 5 || len > MAX_PACKET_BYTES) {
                    reset()
                    return null
                }
                expectedLength = len
                val copyLen = minOf(frame.size, expectedLength)
                System.arraycopy(frame, 0, buffer, 0, copyLen)
                if (copyLen >= expectedLength) {
                    val complete = buffer.copyOfRange(0, expectedLength)
                    reset()
                    return parsePacket(complete)
                }
                return null
            }

            if (expectedLength <= 0) return null
            val offset = FIRST_CHUNK_BYTES + (b0 * NEXT_CHUNK_PAYLOAD_BYTES)
            val payloadLen = frame.size - 1
            if (offset < FIRST_CHUNK_BYTES || payloadLen <= 0 || offset >= expectedLength) {
                reset()
                return null
            }
            val copyLen = minOf(payloadLen, expectedLength - offset)
            System.arraycopy(frame, 1, buffer, offset, copyLen)
            if (offset + copyLen >= expectedLength) {
                val complete = buffer.copyOfRange(0, expectedLength)
                reset()
                return parsePacket(complete)
            }
            return null
        }

        private fun parsePacket(data: ByteArray): ChronosIncomingPacket? {
            if (data.size < 6) return null
            val header = data[0].toInt() and 0xFF
            if (header != 0xAB) return null
            val flag = data[3].toInt() and 0xFF
            val cmd = data[4].toInt() and 0xFF
            val sub = data[5].toInt() and 0xFF

            return when (cmd) {
                0x92 -> {
                    if (sub == 0xC0 && data.size >= 8) {
                        val major = data[6].toInt() and 0xFF
                        val minorPatch = data[7].toInt() and 0xFF
                        ChronosIncomingPacket.WatchInfo("v$major.${minorPatch / 10}.${minorPatch % 10}")
                    } else if (sub == 0x80 && flag == 0xFE && data.size > 6) {
                        ChronosIncomingPacket.EspProperties(
                            String(data, 6, data.size - 6, Charsets.UTF_8)
                        )
                    } else null
                }
                0x91 -> {
                    if (flag == 0xFF && data.size >= 8) {
                        ChronosIncomingPacket.WatchBattery(
                            level = data[7].toInt() and 0xFF,
                            charging = (data[6].toInt() and 0xFF) == 1
                        )
                    } else null
                }
                0x9D -> {
                    if (flag == 0xFF && sub == 0x80 && data.size >= 7) {
                        val action = (0x9D shl 8) or (data[6].toInt() and 0xFF)
                        ChronosIncomingPacket.MusicControl(action)
                    } else null
                }
                0x99 -> {
                    if (flag == 0xFF && sub == 0x80 && data.size >= 7) {
                        val b6 = data[6].toInt() and 0xFF
                        if (b6 == 0xA0 && data.size >= 8) {
                            ChronosIncomingPacket.VolumeLevel(data[7].toInt() and 0xFF)
                        } else {
                            ChronosIncomingPacket.MusicControl((0x99 shl 8) or b6)
                        }
                    } else null
                }
                0x79 -> {
                    if (flag == 0xFF && sub == 0x80 && data.size >= 7 && (data[6].toInt() and 0xFF) == 0x01) {
                        ChronosIncomingPacket.CapturePhoto
                    } else null
                }
                0x7D -> {
                    if (flag == 0xFF && sub == 0x80 && data.size >= 7) {
                        ChronosIncomingPacket.FindPhone((data[6].toInt() and 0xFF) == 0x01)
                    } else null
                }
                0x23 -> {
                    if (flag == 0xFE && sub == 0x80) ChronosIncomingPacket.SyncRequested else null
                }
                else -> null
            }
        }
    }
}
