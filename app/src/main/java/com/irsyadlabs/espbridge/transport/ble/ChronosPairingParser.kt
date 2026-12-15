package com.irsyadlabs.espbridge.transport.ble

import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder

sealed interface PairingQrPayload {
    data class WatchDevice(val address: String, val name: String?) : PairingQrPayload
    data class WifiConfig(val ssid: String, val password: String) : PairingQrPayload
}

/**
 * Parses pairing QR codes from Chronos watches (e.g. {"Name":"Chronos","Mac":"AA:BB:CC:DD:EE:FF"}),
 * raw Bluetooth MAC addresses, deep-links, and standard WIFI: QR payloads.
 */
object ChronosPairingParser {
    private val COLON_MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:\\-]){5}[0-9A-Fa-f]{2}$")
    private val RAW_HEX_MAC_REGEX = Regex("^[0-9A-Fa-f]{12}$")

    fun parseQr(raw: String): PairingQrPayload? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        if (text.startsWith("WIFI:", ignoreCase = true)) {
            val ssid = text.substringAfter("S:", "").substringBefore(";")
            val password = text.substringAfter("P:", "").substringBefore(";")
            if (ssid.isNotBlank()) {
                return PairingQrPayload.WifiConfig(ssid = ssid, password = password)
            }
        }

        if (text.startsWith("{")) {
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json != null) {
                val rawMac = listOf("Mac", "mac", "MAC", "address", "addr")
                    .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
                val normalized = rawMac?.let(::normalizeMac)
                if (normalized != null) {
                    val name = listOf("Name", "name", "deviceName", "watchName")
                        .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
                    return PairingQrPayload.WatchDevice(address = normalized, name = name)
                }
            }
        }

        if (text.contains("://")) {
            runCatching {
                val uri = URI(text)
                val params = parseQueryParams(uri.rawQuery.orEmpty())
                val macParam = params["mac"] ?: params["address"]
                val normalized = macParam?.let(::normalizeMac)
                if (normalized != null) {
                    val nameParam = params["name"]?.takeIf { it.isNotBlank() }
                    return PairingQrPayload.WatchDevice(address = normalized, name = nameParam)
                }
            }
        }

        normalizeMac(text)?.let { mac ->
            return PairingQrPayload.WatchDevice(address = mac, name = null)
        }

        return null
    }

    fun normalizeMac(raw: String): String? {
        val trimmed = raw.trim()
        if (COLON_MAC_REGEX.matches(trimmed)) {
            return trimmed.replace('-', ':').uppercase()
        }
        if (RAW_HEX_MAC_REGEX.matches(trimmed)) {
            return trimmed.uppercase().chunked(2).joinToString(":")
        }
        return null
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(part.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(part.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }
}
