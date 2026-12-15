package com.irsyadlabs.espbridge.transport.ble

import com.irsyadlabs.espbridge.core.model.ChronosAlarm
import com.irsyadlabs.espbridge.core.model.ChronosContact
import com.irsyadlabs.espbridge.core.model.ChronosQrLink
import com.irsyadlabs.espbridge.core.model.ChronosWatchSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneId
import java.util.zip.CRC32

class ChronosBleCodecTest {

    @Test
    fun `time sync encodes 1-based month and year bytes accurately`() {
        val zdt = ZonedDateTime.of(2026, 12, 15, 14, 35, 22, 0, ZoneId.of("Asia/Jakarta"))
        val json = """{"epochSeconds":${zdt.toEpochSecond()},"timezone":"Asia/Jakarta"}"""
        val pkt = ChronosBleCodec.encodeFromBridge(PacketType.TIME_SYNC, json).single()

        assertEquals(0xAB, pkt[0].toInt() and 0xFF)
        assertEquals(0x0B, pkt[2].toInt() and 0xFF)
        assertEquals(0xFF, pkt[3].toInt() and 0xFF)
        assertEquals(0x93, pkt[4].toInt() and 0xFF)
        assertEquals(2026, ((pkt[7].toInt() and 0xFF) shl 8) or (pkt[8].toInt() and 0xFF))
        assertEquals(12, pkt[9].toInt() and 0xFF)
        assertEquals(15, pkt[10].toInt() and 0xFF)
        assertEquals(14, pkt[11].toInt() and 0xFF)
        assertEquals(35, pkt[12].toInt() and 0xFF)
        assertEquals(22, pkt[13].toInt() and 0xFF)
    }

    @Test
    fun `phone battery encodes charging state and clamped level`() {
        val pkt = ChronosBleCodec.encodeFromBridge(
            PacketType.PHONE_STATUS,
            """{"batteryLevel":87,"charging":true}"""
        ).single()

        assertEquals(0x91, pkt[4].toInt() and 0xFF)
        assertEquals(1, pkt[6].toInt() and 0xFF)
        assertEquals(87, pkt[7].toInt() and 0xFF)
    }

    @Test
    fun `notification encodes icon mapping and message payload`() {
        val pkt = ChronosBleCodec.encodeFromBridge(
            PacketType.NOTIFICATION,
            """{"sourceApp":"WhatsApp","primaryText":"Budi","secondaryText":"Halo semua"}"""
        ).single()

        assertEquals(0x72, pkt[4].toInt() and 0xFF)
        assertEquals(0x0A, pkt[6].toInt() and 0xFF) // WhatsApp icon
        assertEquals(0x02, pkt[7].toInt() and 0xFF) // store & notify
        val msg = String(pkt, 8, pkt.size - 8, Charsets.UTF_8)
        assertEquals("Budi: Halo semua", msg)
    }

    @Test
    fun `weather encodes city, weekly daily, high-low, uv-pressure, and hourly batches`() {
        val hourlyJson = (0 until 24).joinToString(",", "[", "]") { h ->
            """{"hour":$h,"temp":${20 + (h % 10)},"windKmh":12,"humidity":70,"uv":4,"condition":"sunny"}"""
        }
        val dailyJson = (0 until 7).joinToString(",", "[", "]") { d ->
            val temp = if (d == 6) -3 else 25 + d
            """{"temp":$temp,"high":${temp + 3},"low":${temp - 4},"condition":"rain"}"""
        }
        val json = """{
            "temperatureC": 27.4,
            "condition": "rain",
            "location": "Bandung",
            "uvIndex": 6,
            "pressureHpa": 1009,
            "dailyForecast": $dailyJson,
            "hourlyForecast": $hourlyJson
        }"""
        val pkts = ChronosBleCodec.encodeFromBridge(PacketType.WEATHER, json)
        // City (0xEA 0x7E 0x01), Daily (0x7E), High/Low (0x88), UV/Pressure (0x8A), 2 hourly batches (0xEA 0x7E 0x02)
        assertEquals(6, pkts.size)
        assertEquals(0xEA, pkts[0][0].toInt() and 0xFF)
        assertEquals("Bandung", String(pkts[0], 7, pkts[0].size - 7, Charsets.UTF_8))

        val dailyPkt = pkts[1]
        assertEquals(0x7E, dailyPkt[4].toInt() and 0xFF)
        assertEquals(6 + 14, dailyPkt.size)
        // Day 6 negative temp (-3) -> sign bit 1, abs 3
        assertEquals(1, dailyPkt[6 + 12].toInt() and 1)
        assertEquals(3, dailyPkt[6 + 13].toInt() and 0xFF)

        val hlPkt = pkts[2]
        assertEquals(0x88, hlPkt[4].toInt() and 0xFF)
        // Day 6 low = -7 -> bit 7 set + 7
        assertEquals(0x80 or 7, hlPkt[6 + 13].toInt() and 0xFF)

        val uvPkt = pkts[3]
        assertEquals(0x8A, uvPkt[4].toInt() and 0xFF)
        assertEquals(6, uvPkt[6].toInt() and 0xFF)
        assertEquals(1009, ((uvPkt[7].toInt() and 0xFF) shl 8) or (uvPkt[8].toInt() and 0xFF))

        assertEquals(12, pkts[4][6].toInt() and 0xFF) // first batch 12 hours
        assertEquals(0, pkts[4][7].toInt() and 0xFF)
        assertEquals(12, pkts[5][6].toInt() and 0xFF) // second batch 12 hours
        assertEquals(12, pkts[5][7].toInt() and 0xFF)
    }

    @Test
    fun `navigation emits 3 icon bitmap chunks and matching CRC in nav data`() {
        val pkts = ChronosBleCodec.encodeFromBridge(
            PacketType.NAVIGATION,
            """{"active":true,"maneuver":"LEFT","distanceText":"150 m","roadName":"Jl. Merdeka","destinationDistanceText":"2.1 km","time":"8 min"}"""
        )
        assertEquals(4, pkts.size)
        for (pos in 0 until 3) {
            val iconPkt = pkts[pos]
            assertEquals(0xEE, iconPkt[4].toInt() and 0xFF)
            assertEquals(pos, iconPkt[6].toInt() and 0xFF)
            assertEquals(11 + 96, iconPkt.size)
        }
        val bitmap = ByteArray(288)
        for (pos in 0 until 3) {
            System.arraycopy(pkts[pos], 11, bitmap, pos * 96, 96)
        }
        val expectedCrc = CRC32().apply { update(bitmap) }.value
        val navPkt = pkts[3]
        assertEquals(0xEF, navPkt[4].toInt() and 0xFF)
        assertEquals(1, navPkt[6].toInt() and 0xFF) // hasIcon = true
        val crcFromNav = ((navPkt[8].toLong() and 0xFF) shl 24) or
            ((navPkt[9].toLong() and 0xFF) shl 16) or
            ((navPkt[10].toLong() and 0xFF) shl 8) or
            (navPkt[11].toLong() and 0xFF)
        assertEquals(expectedCrc, crcFromNav)
    }

    @Test
    fun `contacts BCD nibble swap matches ChronosESP32 C++ decoding`() {
        val contacts = listOf(
            ChronosContact("Ibu", "+628123456789", isSos = false),
            ChronosContact("Darurat", "112", isSos = true)
        )
        val pkts = ChronosBleCodec.encodeContacts(contacts)
        assertEquals(5, pkts.size)

        val header = pkts[0]
        assertEquals(0xA5, header[4].toInt() and 0xFF)
        assertEquals(1, header[6].toInt() and 0xFF) // sos index = 1
        assertEquals(2, header[7].toInt() and 0xFF) // size = 2

        val name0 = pkts[1]
        assertEquals(0xA2, name0[4].toInt() and 0xFF)
        assertEquals("Ibu", String(name0, 6, name0.size - 6, Charsets.UTF_8))

        val num0 = pkts[2]
        assertEquals(0xA3, num0[4].toInt() and 0xFF)
        val nSize = num0[6].toInt() and 0xFF
        // Mirror exact C++ logic from ChronosESP32.cpp:1907-1919
        val decoded = StringBuilder()
        for (i in 7 until num0.size) {
            val hex = "%02X".format(num0[i].toInt() and 0xFF)
            decoded.append(hex[1]).append(hex[0])
        }
        val finalNumber = decoded.toString().replace("A", "+").substring(0, nSize)
        assertEquals("+628123456789", finalNumber)
    }

    @Test
    fun `alarms, qr links, and watch settings encode expected opcodes`() {
        val alarmPkt = ChronosBleCodec.encodeAlarm(
            ChronosAlarm(index = 2, hour = 5, minute = 30, repeatMask = 0x1F, enabled = true)
        )
        assertEquals(0x73, alarmPkt[4].toInt() and 0xFF)
        assertEquals(2, alarmPkt[6].toInt() and 0xFF)
        assertEquals(1, alarmPkt[7].toInt() and 0xFF)
        assertEquals(5, alarmPkt[8].toInt() and 0xFF)
        assertEquals(30, alarmPkt[9].toInt() and 0xFF)
        assertEquals(0x1F, alarmPkt[10].toInt() and 0xFF)

        val qrPkts = ChronosBleCodec.encodeQrLinks(
            listOf(ChronosQrLink(0, "Web", "https://chronos.ke/"))
        )
        assertEquals(2, qrPkts.size)
        assertEquals(0xA8, qrPkts[0][4].toInt() and 0xFF)
        assertEquals(0xFF, qrPkts[0][3].toInt() and 0xFF)
        assertEquals("https://chronos.ke/", String(qrPkts[0], 6, qrPkts[0].size - 6, Charsets.UTF_8))
        assertEquals(0xFE, qrPkts[1][3].toInt() and 0xFF)
        assertEquals(1, qrPkts[1][5].toInt() and 0xFF)

        val settingsPkts = ChronosBleCodec.encodeWatchSettings(ChronosWatchSettings())
        assertEquals(10, settingsPkts.size)
        assertEquals(listOf(0x7C, 0x77, 0x78, 0x79, 0x7B, 0x76, 0x7F, 0x75, 0x53, 0x74),
            settingsPkts.map { it[4].toInt() and 0xFF })
    }

    @Test
    fun `chunkPacket and Decoder reassemble multi-frame ChronosESP32 packets`() {
        val summary = "ChronosESP32 v1.9.1\nESP32-C6 @160Mhz Cores:1 rev0\nRAM: 320kB Flash: 4MB"
        val summaryBytes = summary.toByteArray(Charsets.UTF_8)
        val lenAfterHeader = 3 + summaryBytes.size
        val raw = ByteArray(3 + lenAfterHeader).apply {
            this[0] = 0xAB.toByte()
            this[1] = ((lenAfterHeader shr 8) and 0xFF).toByte()
            this[2] = (lenAfterHeader and 0xFF).toByte()
            this[3] = 0xFE.toByte()
            this[4] = 0x92.toByte()
            this[5] = 0x80.toByte()
            System.arraycopy(summaryBytes, 0, this, 6, summaryBytes.size)
        }

        val frames = ChronosBleCodec.chunkPacket(raw)
        assertTrue(frames.size >= 3)
        assertEquals(20, frames[0].size)

        val decoder = ChronosBleCodec.Decoder()
        frames.dropLast(1).forEach { frame ->
            assertNull(decoder.feed(frame))
        }
        val decoded = decoder.feed(frames.last()) as ChronosIncomingPacket.EspProperties
        assertEquals(summary, decoded.summary)
    }

    @Test
    fun `decoder parses battery, music control, find phone, and capture photo`() {
        val decoder = ChronosBleCodec.Decoder()

        val battery = decoder.feed(
            byteArrayOf(0xAB.toByte(), 0x00, 0x05, 0xFF.toByte(), 0x91.toByte(), 0x80.toByte(), 0x01, 78)
        ) as ChronosIncomingPacket.WatchBattery
        assertEquals(78, battery.level)
        assertTrue(battery.charging)

        val music = decoder.feed(
            byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x9D.toByte(), 0x80.toByte(), 0x03)
        ) as ChronosIncomingPacket.MusicControl
        assertEquals(0x9D03, music.action)

        val find = decoder.feed(
            byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x7D, 0x80.toByte(), 0x01)
        ) as ChronosIncomingPacket.FindPhone
        assertTrue(find.active)

        val capture = decoder.feed(
            byteArrayOf(0xAB.toByte(), 0x00, 0x04, 0xFF.toByte(), 0x79, 0x80.toByte(), 0x01)
        )
        assertEquals(ChronosIncomingPacket.CapturePhoto, capture)
    }
}
