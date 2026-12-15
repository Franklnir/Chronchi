package com.irsyadlabs.espbridge.transport.ble

import android.os.Build
import com.irsyadlabs.espbridge.core.model.ChronosAlarm
import com.irsyadlabs.espbridge.core.model.ChronosContact
import com.irsyadlabs.espbridge.core.model.ChronosQrLink
import com.irsyadlabs.espbridge.core.model.ChronosWatchSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.zip.CRC32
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

        return packets
    }

    fun encodeFromBridge(type: PacketType, jsonPayload: String): List<ByteArray> {
        val json = runCatching { JSONObject(jsonPayload) }.getOrNull() ?: JSONObject()
        return when (type) {
            PacketType.TIME_SYNC -> listOf(encodeTimeSync(json))
            PacketType.PHONE_STATUS -> listOf(encodePhoneBattery(json))
            PacketType.WEATHER -> encodeWeather(json)
            PacketType.NOTIFICATION -> encodeNotification(json)?.let(::listOf) ?: emptyList()
            PacketType.NAVIGATION -> encodeNavigation(json)
            PacketType.LOCATION -> encodeLocation(json)?.let(::listOf) ?: emptyList()
            PacketType.SYNC_END -> listOf(encodeSyncComplete())
            PacketType.SYNC_BEGIN,
            PacketType.NETWORK_STATUS -> emptyList()
            else -> emptyList()
        }
    }

    fun encodeFindWatch(): ByteArray =
        byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x71, 0x80.toByte(), 0x01)

    fun encodeSyncComplete(): ByteArray =
        byteArrayOf(0xAB.toByte(), 0x00, 0x03, 0xFE.toByte(), 0x20, 0x80.toByte())

    fun encodeCameraReady(ready: Boolean): ByteArray =
        byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x04,
            0xFF.toByte(),
            0x79,
            0x80.toByte(),
            if (ready) 0x01 else 0x00
        )

    fun encodeRingerAlert(caller: String, ringing: Boolean): ByteArray {
        val text = caller.ifBlank { "Incoming Call" }.toByteArray(Charsets.UTF_8).takeBytes(120)
        val payload = ByteArrayOutputStream().apply {
            write(0x80)
            write(if (ringing) 0x01 else 0x02)
            write(0x02)
            write(text)
        }.toByteArray()
        return buildAbPacket(0xFF.toByte(), 0x72, payload)
    }

    fun encodeAlarm(alarm: ChronosAlarm): ByteArray = byteArrayOf(
        0xAB.toByte(),
        0x00,
        0x08,
        0xFF.toByte(),
        0x73,
        0x80.toByte(),
        (alarm.index and 0x07).toByte(),
        if (alarm.enabled) 0x01 else 0x00,
        alarm.hour.coerceIn(0, 23).toByte(),
        alarm.minute.coerceIn(0, 59).toByte(),
        (alarm.repeatMask and 0x7F).toByte()
    )

    fun encodeAlarms(alarms: List<ChronosAlarm>): List<ByteArray> =
        alarms.take(8).map(::encodeAlarm)

    fun encodeQrLinks(links: List<ChronosQrLink>): List<ByteArray> {
        val trimmed = links.take(9)
        val packets = mutableListOf<ByteArray>()
        trimmed.forEachIndexed { i, item ->
            val urlBytes = item.url.trim().toByteArray(Charsets.UTF_8).takeBytes(240)
            val payload = ByteArrayOutputStream().apply {
                write(i and 0xFF)
                write(urlBytes)
            }.toByteArray()
            packets += buildAbPacket(0xFF.toByte(), 0xA8.toByte(), payload)
        }
        packets += byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x03,
            0xFE.toByte(),
            0xA8.toByte(),
            (trimmed.size and 0xFF).toByte()
        )
        return packets
    }

    fun encodeContacts(contacts: List<ChronosContact>): List<ByteArray> {
        val trimmed = contacts.take(255)
        if (trimmed.isEmpty()) {
            return listOf(byteArrayOf(0xAB.toByte(), 0x00, 0x05, 0xFE.toByte(), 0xA5.toByte(), 0x80.toByte(), 0x00, 0x00))
        }
        val sosIdx = trimmed.indexOfFirst { it.isSos }.let { if (it >= 0) it else 0 }
        val packets = mutableListOf<ByteArray>()
        packets += byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x05,
            0xFE.toByte(),
            0xA5.toByte(),
            0x80.toByte(),
            (sosIdx and 0xFF).toByte(),
            (trimmed.size and 0xFF).toByte()
        )
        trimmed.forEachIndexed { pos, contact ->
            val nameBytes = contact.name.trim().ifBlank { "Contact ${pos + 1}" }
                .toByteArray(Charsets.UTF_8)
                .takeBytes(64)
            val namePayload = ByteArrayOutputStream().apply {
                write(pos and 0xFF)
                write(nameBytes)
            }.toByteArray()
            packets += buildAbPacket(0xFE.toByte(), 0xA2.toByte(), namePayload)

            val sanitized = sanitizePhoneDigits(contact.number)
            val bcd = encodeBcdNibbleSwapped(sanitized)
            val numPayload = ByteArrayOutputStream().apply {
                write(pos and 0xFF)
                write(sanitized.length and 0xFF)
                write(bcd)
            }.toByteArray()
            packets += buildAbPacket(0xFE.toByte(), 0xA3.toByte(), numPayload)
        }
        return packets
    }

    fun encodeWatchSettings(s: ChronosWatchSettings): List<ByteArray> {
        val packets = mutableListOf<ByteArray>()
        // 0x7C: 24-hour mode (0 = 24h, 1 = 12h)
        packets += byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x7C, 0x80.toByte(), if (s.hour24) 0x00 else 0x01)
        // 0x77: Raise to wake
        packets += byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x77, 0x80.toByte(), if (s.raiseToWake) 0x01 else 0x00)
        // 0x78: Hourly measurement
        packets += byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x78, 0x80.toByte(), if (s.hourlyMeasurement) 0x01 else 0x00)
        // 0x79: Camera ready state
        packets += encodeCameraReady(s.cameraReady)
        // 0x7B: Watch language
        packets += byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x7B, 0x80.toByte(), (s.languageId and 0xFF).toByte())
        // 0x76: Quiet hours / DND
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x08, 0xFF.toByte(), 0x76, 0x80.toByte(),
            if (s.quietHoursEnabled) 0x01 else 0x00,
            s.quietStartHour.coerceIn(0, 23).toByte(),
            s.quietStartMinute.coerceIn(0, 59).toByte(),
            s.quietEndHour.coerceIn(0, 23).toByte(),
            s.quietEndMinute.coerceIn(0, 59).toByte()
        )
        // 0x7F: Sleep schedule
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x08, 0xFF.toByte(), 0x7F, 0x80.toByte(),
            if (s.sleepEnabled) 0x01 else 0x00,
            s.sleepStartHour.coerceIn(0, 23).toByte(),
            s.sleepStartMinute.coerceIn(0, 59).toByte(),
            s.sleepEndHour.coerceIn(0, 23).toByte(),
            s.sleepEndMinute.coerceIn(0, 59).toByte()
        )
        // 0x75: Sedentary reminder
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x09, 0xFF.toByte(), 0x75, 0x80.toByte(),
            if (s.sedentaryEnabled) 0x01 else 0x00,
            s.sedentaryStartHour.coerceIn(0, 23).toByte(),
            s.sedentaryStartMinute.coerceIn(0, 59).toByte(),
            s.sedentaryEndHour.coerceIn(0, 23).toByte(),
            s.sedentaryEndMinute.coerceIn(0, 59).toByte(),
            s.sedentaryIntervalMinutes.coerceIn(15, 240).toByte()
        )
        // 0x53: Water reminder
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x09, 0xFF.toByte(), 0x53, 0x80.toByte(),
            if (s.waterEnabled) 0x01 else 0x00,
            s.waterStartHour.coerceIn(0, 23).toByte(),
            s.waterStartMinute.coerceIn(0, 59).toByte(),
            s.waterEndHour.coerceIn(0, 23).toByte(),
            s.waterEndMinute.coerceIn(0, 59).toByte(),
            s.waterIntervalMinutes.coerceIn(15, 240).toByte()
        )
        // 0x74: User profile
        packets += byteArrayOf(
            0xAB.toByte(), 0x00, 0x0A, 0xFF.toByte(), 0x74, 0x80.toByte(),
            s.userStepLengthCm.coerceIn(30, 150).toByte(),
            s.userAge.coerceIn(5, 120).toByte(),
            s.userHeightCm.coerceIn(80, 240).toByte(),
            s.userWeightKg.coerceIn(20, 220).toByte(),
            if (s.metricUnits) 0x00 else 0x01,
            s.userStepTargetK.coerceIn(1, 50).toByte(),
            if (s.fahrenheit) 0x01 else 0x00
        )
        return packets
    }

    fun encodeMusicMetadata(
        playing: Boolean,
        appName: String,
        packageName: String,
        title: String,
        artist: String,
        bgColor: Int = 0x1E293B,
        textColor: Int = 0xFFFFFF
    ): List<ByteArray> {
        val packets = mutableListOf<ByteArray>()
        val appBytes = appName.ifBlank { "Music" }.toByteArray(Charsets.UTF_8).takeBytes(48)
        val pkgBytes = packageName.toByteArray(Charsets.UTF_8).takeBytes(64)
        val statePayload = ByteArrayOutputStream().apply {
            write(0x80)
            write(if (playing) 0x01 else 0x00)
            write((bgColor shr 16) and 0xFF)
            write((bgColor shr 8) and 0xFF)
            write(bgColor and 0xFF)
            write((textColor shr 16) and 0xFF)
            write((textColor shr 8) and 0xFF)
            write(textColor and 0xFF)
            write(appBytes); write(0x00)
            write(pkgBytes); write(0x00)
        }.toByteArray()
        packets += buildAbPacket(0xFE.toByte(), 0x9D.toByte(), statePayload)

        if (title.isNotBlank()) {
            val titleBytes = title.toByteArray(Charsets.UTF_8).takeBytes(120)
            val titlePayload = ByteArrayOutputStream().apply {
                write(0x81)
                write(0x00)
                write(titleBytes); write(0x00)
            }.toByteArray()
            packets += buildAbPacket(0xFE.toByte(), 0x9D.toByte(), titlePayload)
        }

        if (artist.isNotBlank()) {
            val artistBytes = artist.toByteArray(Charsets.UTF_8).takeBytes(120)
            val artistPayload = ByteArrayOutputStream().apply {
                write(0x82)
                write(0x00)
                write(artistBytes); write(0x00)
            }.toByteArray()
            packets += buildAbPacket(0xFE.toByte(), 0x9D.toByte(), artistPayload)
        }
        return packets
    }

    fun sanitizePhoneDigits(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.trim()) {
            if (ch in '0'..'9' || (ch == '+' && sb.isEmpty())) {
                sb.append(ch)
            }
        }
        return sb.toString().take(32)
    }

    /**
     * Encodes phone digits ('0'..'9', '+') into nibble-swapped BCD matching ChronosESP32.cpp:1908-1919.
     */
    fun encodeBcdNibbleSwapped(digits: String): ByteArray {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < digits.length) {
            val lowNibble = charToBcdNibble(digits[i])
            val highNibble = if (i + 1 < digits.length) charToBcdNibble(digits[i + 1]) else 0x0F
            out.write((highNibble shl 4) or lowNibble)
            i += 2
        }
        return out.toByteArray()
    }

    private fun charToBcdNibble(ch: Char): Int = when (ch) {
        in '0'..'9' -> ch - '0'
        '+' -> 0x0A
        else -> 0x0F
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

        val dailyArr = json.optJSONArray("dailyForecast")
        if (dailyArr != null && dailyArr.length() > 0) {
            val count = minOf(dailyArr.length(), 7)
            val dailyPayload = ByteArrayOutputStream().apply { write(0x80) }
            val highLowPayload = ByteArrayOutputStream().apply { write(0x80) }
            for (k in 0 until count) {
                val item = dailyArr.getJSONObject(k)
                val temp = item.optInt("temp", 0)
                val high = item.optInt("high", temp)
                val low = item.optInt("low", temp)
                val icon = mapWeatherIcon(item.optString("condition"))
                val signBit = if (temp < 0) 1 else 0
                dailyPayload.write(((icon and 0x0F) shl 4) or signBit)
                dailyPayload.write(abs(temp).coerceAtMost(127))

                val hByte = (if (high < 0) 0x80 else 0) or (abs(high) and 0x7F)
                val lByte = (if (low < 0) 0x80 else 0) or (abs(low) and 0x7F)
                highLowPayload.write(hByte)
                highLowPayload.write(lByte)
            }
            packets += buildAbPacket(0xFF.toByte(), 0x7E, dailyPayload.toByteArray())
            packets += buildAbPacket(0xFF.toByte(), 0x88.toByte(), highLowPayload.toByteArray())
        } else {
            val temp = json.optDouble("temperatureC", 0.0).roundToInt()
            val icon = mapWeatherIcon(json.optString("condition"))
            val signBit = if (temp < 0) 1 else 0
            val absTemp = abs(temp).coerceAtMost(127)
            val byte6 = ((icon and 0x0F) shl 4) or signBit
            packets += byteArrayOf(
                0xAB.toByte(), 0x00, 0x05, 0xFF.toByte(), 0x7E, 0x80.toByte(), byte6.toByte(), absTemp.toByte()
            )
        }

        // 0x8A: UV and Pressure
        val uv = json.optInt("uvIndex", 0).coerceIn(0, 255)
        val pressure = json.optInt("pressureHpa", 1013).coerceIn(0, 65535)
        packets += byteArrayOf(
            0xAB.toByte(),
            0x00,
            0x06,
            0xFE.toByte(),
            0x8A.toByte(),
            0x80.toByte(),
            uv.toByte(),
            ((pressure shr 8) and 0xFF).toByte(),
            (pressure and 0xFF).toByte()
        )

        // 0xEA 0x7E 0x02: Hourly Forecast (split into safe batches of 12 hours)
        val hourlyArr = json.optJSONArray("hourlyForecast")
        if (hourlyArr != null && hourlyArr.length() > 0) {
            packets += encodeHourlyWeather(hourlyArr)
        }

        return packets
    }

    private fun encodeHourlyWeather(hourlyArr: JSONArray): List<ByteArray> {
        val total = minOf(hourlyArr.length(), 24)
        val packets = mutableListOf<ByteArray>()
        var offset = 0
        while (offset < total) {
            val batchSize = minOf(12, total - offset)
            val payload = ByteArrayOutputStream().apply {
                write(0x02)
                write(batchSize)
                write(offset)
                for (z in 0 until batchSize) {
                    val item = hourlyArr.getJSONObject(offset + z)
                    val temp = item.optInt("temp", 0)
                    val wind = item.optInt("windKmh", 0).coerceIn(0, 65535)
                    val humidity = item.optInt("humidity", 0).coerceIn(0, 100)
                    val uv = item.optInt("uv", 0).coerceIn(0, 255)
                    val icon = mapWeatherIcon(item.optString("condition"))
                    val signBit = if (temp < 0) 1 else 0
                    write(((icon and 0x0F) shl 4) or signBit)
                    write(abs(temp).coerceAtMost(127))
                    write((wind shr 8) and 0xFF)
                    write(wind and 0xFF)
                    write(humidity)
                    write(uv)
                }
            }.toByteArray()
            packets += buildEaPacket(0xFE.toByte(), 0x7E, payload)
            offset += batchSize
        }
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
            write(0x02)
            write(messageBytes)
        }.toByteArray()
        return buildAbPacket(0xFF.toByte(), 0x72, payload)
    }

    private fun encodeNavigation(json: JSONObject): List<ByteArray> {
        val active = json.optBoolean("active", false)
        if (!active) {
            return listOf(byteArrayOf(0xAB.toByte(), 0x00, 0x03, 0xFE.toByte(), 0xEF.toByte(), 0x00))
        }

        val packets = mutableListOf<ByteArray>()
        val distanceText = json.optString("distanceText").trim()
        val maneuver = json.optString("maneuver").trim()
        val roadName = json.optString("roadName").trim()
        val destDistance = json.optString("destinationDistanceText").trim()
        val time = json.optString("time").trim()

        val bitmap = buildManeuverIcon48x48(maneuver)
        val crc = CRC32().apply { update(bitmap) }.value
        for (pos in 0 until 3) {
            val chunkPayload = ByteArrayOutputStream().apply {
                write(0x80)
                write(pos)
                write(((crc shr 24) and 0xFF).toInt())
                write(((crc shr 16) and 0xFF).toInt())
                write(((crc shr 8) and 0xFF).toInt())
                write((crc and 0xFF).toInt())
                write(bitmap, pos * 96, 96)
            }.toByteArray()
            packets += buildAbPacket(0xFE.toByte(), 0xEE.toByte(), chunkPayload)
        }

        val title = distanceText.ifBlank { maneuver.ifBlank { "Navigating" } }.toByteArray(Charsets.UTF_8).takeBytes(48)
        val duration = time.ifBlank { "--" }.toByteArray(Charsets.UTF_8).takeBytes(32)
        val distance = destDistance.toByteArray(Charsets.UTF_8).takeBytes(32)
        val eta = time.toByteArray(Charsets.UTF_8).takeBytes(32)
        val directions = roadName.ifBlank { maneuver }.toByteArray(Charsets.UTF_8).takeBytes(96)
        val speed = ByteArray(0)

        val payload = ByteArrayOutputStream().apply {
            write(0x80)
            write(0x01) // hasIcon = true
            write(0x01) // isNavigation = true
            write(((crc shr 24) and 0xFF).toInt())
            write(((crc shr 16) and 0xFF).toInt())
            write(((crc shr 8) and 0xFF).toInt())
            write((crc and 0xFF).toInt())
            write(title); write(0x00)
            write(duration); write(0x00)
            write(distance); write(0x00)
            write(eta); write(0x00)
            write(directions); write(0x00)
            write(speed); write(0x00)
        }.toByteArray()
        packets += buildAbPacket(0xFE.toByte(), 0xEF.toByte(), payload)
        return packets
    }

    /**
     * Generates a 48x48 1-bit monochrome navigation icon (288 bytes) for ChronosESP32.
     */
    fun buildManeuverIcon48x48(maneuver: String): ByteArray {
        val buf = ByteArray(288)
        fun setPixel(x: Int, y: Int) {
            if (x !in 0..47 || y !in 0..47) return
            val bitIndex = y * 48 + x
            buf[bitIndex ushr 3] = (buf[bitIndex ushr 3].toInt() or (0x80 ushr (bitIndex and 7))).toByte()
        }
        fun drawLine(x0: Int, y0: Int, x1: Int, y1: Int, thickness: Int = 4) {
            val steps = maxOf(abs(x1 - x0), abs(y1 - y0), 1)
            val r = thickness / 2
            for (s in 0..steps) {
                val px = x0 + (x1 - x0) * s / steps
                val py = y0 + (y1 - y0) * s / steps
                for (dx in -r..r) for (dy in -r..r) setPixel(px + dx, py + dy)
            }
        }
        when (maneuver.uppercase()) {
            "LEFT" -> {
                drawLine(28, 40, 28, 18, 5)
                drawLine(28, 18, 10, 18, 5)
                drawLine(10, 18, 18, 10, 4)
                drawLine(10, 18, 18, 26, 4)
            }
            "RIGHT" -> {
                drawLine(20, 40, 20, 18, 5)
                drawLine(20, 18, 38, 18, 5)
                drawLine(38, 18, 30, 10, 4)
                drawLine(38, 18, 30, 26, 4)
            }
            "SLIGHT_LEFT" -> {
                drawLine(28, 40, 28, 26, 5)
                drawLine(28, 26, 14, 12, 5)
                drawLine(14, 12, 24, 12, 4)
                drawLine(14, 12, 14, 22, 4)
            }
            "SLIGHT_RIGHT" -> {
                drawLine(20, 40, 20, 26, 5)
                drawLine(20, 26, 34, 12, 5)
                drawLine(34, 12, 24, 12, 4)
                drawLine(34, 12, 34, 22, 4)
            }
            "ROUNDABOUT" -> {
                for (y in 12..32) for (x in 14..34) {
                    val distSq = (x - 24) * (x - 24) + (y - 22) * (y - 22)
                    if (distSq in 49..100) setPixel(x, y)
                }
                drawLine(24, 42, 24, 31, 4)
                drawLine(24, 12, 24, 6, 4)
                drawLine(24, 6, 18, 11, 4)
                drawLine(24, 6, 30, 11, 4)
            }
            "ARRIVE" -> {
                for (y in 10..30) for (x in 14..34) {
                    val distSq = (x - 24) * (x - 24) + (y - 20) * (y - 20)
                    if (distSq in 36..100) setPixel(x, y)
                }
                drawLine(24, 30, 24, 42, 5)
            }
            else -> { // STRAIGHT / UNKNOWN
                drawLine(24, 40, 24, 10, 5)
                drawLine(24, 10, 14, 20, 4)
                drawLine(24, 10, 34, 20, 4)
            }
        }
        return buf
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
            write(0x00)
            write(0x00)
        }.toByteArray()
        val payload = ByteArrayOutputStream().apply {
            write(0x00)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return buildEaPacket(0xFE.toByte(), 0x7F, payload)
    }

    private fun buildAbPacket(flag: Byte, cmd: Byte, dataFromIndex5: ByteArray): ByteArray {
        val lenAfterHeader = 2 + dataFromIndex5.size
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
