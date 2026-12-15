package com.irsyadlabs.espbridge.transport.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChronosPairingParserTest {

    @Test
    fun `parses Chronos watch Connect QR JSON`() {
        val raw = """{"Name":"Chronos C6", "Mac":"a4:cf:12:34:56:78"}"""
        val parsed = ChronosPairingParser.parseQr(raw) as PairingQrPayload.WatchDevice
        assertEquals("A4:CF:12:34:56:78", parsed.address)
        assertEquals("Chronos C6", parsed.name)
    }

    @Test
    fun `parses raw MAC formats and deep links`() {
        val hyphenMac = ChronosPairingParser.parseQr("11-22-33-aa-bb-cc") as PairingQrPayload.WatchDevice
        assertEquals("11:22:33:AA:BB:CC", hyphenMac.address)
        assertNull(hyphenMac.name)

        val compactMac = ChronosPairingParser.parseQr("aabbccddeeff") as PairingQrPayload.WatchDevice
        assertEquals("AA:BB:CC:DD:EE:FF", compactMac.address)

        val deepLink = ChronosPairingParser.parseQr("chronos://connect?mac=AA:BB:CC:11:22:33&name=My%20Watch")
            as PairingQrPayload.WatchDevice
        assertEquals("AA:BB:CC:11:22:33", deepLink.address)
        assertEquals("My Watch", deepLink.name)
    }

    @Test
    fun `parses WiFi QR and rejects invalid payloads`() {
        val wifi = ChronosPairingParser.parseQr("WIFI:T:WPA;S:LabWifi;P:secret123;;") as PairingQrPayload.WifiConfig
        assertEquals("LabWifi", wifi.ssid)
        assertEquals("secret123", wifi.password)

        assertNull(ChronosPairingParser.parseQr("not-a-mac"))
        assertNull(ChronosPairingParser.parseQr("""{"Name":"MissingMac"}"""))
        assertNull(ChronosPairingParser.parseQr(""))
    }
}
