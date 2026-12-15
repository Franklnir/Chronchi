package com.irsyadlabs.espbridge.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.irsyadlabs.espbridge.core.model.AppTheme
import com.irsyadlabs.espbridge.core.model.ChronosAlarm
import com.irsyadlabs.espbridge.core.model.ChronosContact
import com.irsyadlabs.espbridge.core.model.ChronosDefaults
import com.irsyadlabs.espbridge.core.model.ChronosQrLink
import com.irsyadlabs.espbridge.core.model.ChronosWatchSettings
import com.irsyadlabs.espbridge.core.model.ConnectionMode
import com.irsyadlabs.espbridge.core.model.SupportedSources
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.espBridgeDataStore by preferencesDataStore(name = "espbridge_settings")

data class LocalSettings(
    val onboardingComplete: Boolean = false,
    val selectedSourceIds: Set<String> = SupportedSources.all.filter { it.defaultEnabled }.map { it.id }.toSet(),
    val connectionMode: ConnectionMode = ConnectionMode.AUTOMATIC,
    val autoConnect: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val trustedDeviceAddress: String? = null,
    val trustedDeviceName: String? = null,
    val deviceId: String? = null,
    val demoLoggedIn: Boolean = false,
    val demoEmail: String? = null,
    val weatherTemperature: Double? = null,
    val weatherCondition: String? = null,
    val weatherLocation: String? = null,
    val weatherUpdatedAt: Long = 0L,
    val keepBackgroundConnection: Boolean = true,
    val appTheme: AppTheme = AppTheme.ILLUSTRATIVE,
    val firebaseDatabaseSecret: String? = null,
    // Dual Operating Mode & Xiaozhi AI Session
    val operatingMode: String = "", // "CHRONCHI_BLE" or "XIAOZHI_AI"
    val xiaozhiAccessToken: String? = null,
    val xiaozhiRefreshToken: String? = null,
    val xiaozhiUsername: String? = null,
    val xiaozhiUserId: Int? = null,
    val xiaozhiRole: String? = null,
    val xiaozhiMcpConnected: Boolean = false,
    val xiaozhiMcpTokenPreview: String? = null,
    // Chronos Watch Companion Settings
    val chronosAlarms: List<ChronosAlarm> = ChronosDefaults.defaultAlarms,
    val chronosQrLinks: List<ChronosQrLink> = ChronosDefaults.defaultQrLinks,
    val chronosContacts: List<ChronosContact> = emptyList(),
    val chronosWatchSettings: ChronosWatchSettings = ChronosWatchSettings()
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val onboardingComplete = booleanPreferencesKey("onboarding_complete")
        val selectedSources = stringSetPreferencesKey("selected_sources")
        val connectionMode = stringPreferencesKey("connection_mode")
        val autoConnect = booleanPreferencesKey("auto_connect")
        val cloudSync = booleanPreferencesKey("cloud_sync")
        val trustedDeviceAddress = stringPreferencesKey("trusted_device_address")
        val trustedDeviceName = stringPreferencesKey("trusted_device_name")
        val deviceId = stringPreferencesKey("device_id")
        val demoLoggedIn = booleanPreferencesKey("demo_logged_in")
        val demoEmail = stringPreferencesKey("demo_email")
        val weatherTemperatureMilli = intPreferencesKey("weather_temperature_milli")
        val weatherCondition = stringPreferencesKey("weather_condition")
        val weatherLocation = stringPreferencesKey("weather_location")
        val weatherUpdatedAt = longPreferencesKey("weather_updated_at")
        val keepBackgroundConnection = booleanPreferencesKey("keep_background_connection")
        val appTheme = stringPreferencesKey("app_theme")
        val firebaseDatabaseSecret = stringPreferencesKey("firebase_database_secret")
        // Xiaozhi Keys
        val operatingMode = stringPreferencesKey("operating_mode")
        val xiaozhiAccessToken = stringPreferencesKey("xiaozhi_access_token")
        val xiaozhiRefreshToken = stringPreferencesKey("xiaozhi_refresh_token")
        val xiaozhiUsername = stringPreferencesKey("xiaozhi_username")
        val xiaozhiUserId = intPreferencesKey("xiaozhi_user_id")
        val xiaozhiRole = stringPreferencesKey("xiaozhi_role")
        val xiaozhiMcpConnected = booleanPreferencesKey("xiaozhi_mcp_connected")
        val xiaozhiMcpTokenPreview = stringPreferencesKey("xiaozhi_mcp_token_preview")
        // Chronos Keys
        val chronosAlarmsJson = stringPreferencesKey("chronos_alarms_json")
        val chronosQrLinksJson = stringPreferencesKey("chronos_qr_links_json")
        val chronosContactsJson = stringPreferencesKey("chronos_contacts_json")
        val chronosWatchSettingsJson = stringPreferencesKey("chronos_watch_settings_json")
    }

    val settings: Flow<LocalSettings> = context.espBridgeDataStore.data.map { prefs ->
        val defaultSources = SupportedSources.all.filter { it.defaultEnabled }.map { it.id }.toSet()
        LocalSettings(
            onboardingComplete = prefs[Keys.onboardingComplete] ?: false,
            selectedSourceIds = prefs[Keys.selectedSources] ?: defaultSources,
            connectionMode = runCatching {
                ConnectionMode.valueOf(prefs[Keys.connectionMode] ?: ConnectionMode.AUTOMATIC.name)
            }.getOrDefault(ConnectionMode.AUTOMATIC),
            autoConnect = prefs[Keys.autoConnect] ?: true,
            cloudSyncEnabled = prefs[Keys.cloudSync] ?: true,
            trustedDeviceAddress = prefs[Keys.trustedDeviceAddress],
            trustedDeviceName = prefs[Keys.trustedDeviceName],
            deviceId = prefs[Keys.deviceId],
            demoLoggedIn = prefs[Keys.demoLoggedIn] ?: false,
            demoEmail = prefs[Keys.demoEmail],
            weatherTemperature = prefs[Keys.weatherTemperatureMilli]?.div(1000.0),
            weatherCondition = prefs[Keys.weatherCondition],
            weatherLocation = prefs[Keys.weatherLocation],
            weatherUpdatedAt = prefs[Keys.weatherUpdatedAt] ?: 0L,
            keepBackgroundConnection = prefs[Keys.keepBackgroundConnection] ?: true,
            appTheme = runCatching {
                AppTheme.valueOf(prefs[Keys.appTheme] ?: AppTheme.ILLUSTRATIVE.name)
            }.getOrDefault(AppTheme.ILLUSTRATIVE),
            firebaseDatabaseSecret = prefs[Keys.firebaseDatabaseSecret],
            operatingMode = prefs[Keys.operatingMode] ?: "",
            xiaozhiAccessToken = prefs[Keys.xiaozhiAccessToken],
            xiaozhiRefreshToken = prefs[Keys.xiaozhiRefreshToken],
            xiaozhiUsername = prefs[Keys.xiaozhiUsername],
            xiaozhiUserId = prefs[Keys.xiaozhiUserId],
            xiaozhiRole = prefs[Keys.xiaozhiRole],
            xiaozhiMcpConnected = prefs[Keys.xiaozhiMcpConnected] ?: false,
            xiaozhiMcpTokenPreview = prefs[Keys.xiaozhiMcpTokenPreview],
            chronosAlarms = decodeAlarms(prefs[Keys.chronosAlarmsJson]),
            chronosQrLinks = decodeQrLinks(prefs[Keys.chronosQrLinksJson]),
            chronosContacts = decodeContacts(prefs[Keys.chronosContactsJson]),
            chronosWatchSettings = decodeWatchSettings(prefs[Keys.chronosWatchSettingsJson])
        )
    }

    suspend fun setOnboardingComplete(value: Boolean) = context.espBridgeDataStore.edit {
        it[Keys.onboardingComplete] = value
    }

    suspend fun setSourceEnabled(sourceId: String, enabled: Boolean) = context.espBridgeDataStore.edit { prefs ->
        val current = (prefs[Keys.selectedSources]
            ?: SupportedSources.all.filter { it.defaultEnabled }.map { it.id }.toSet()).toMutableSet()
        if (enabled) current += sourceId else current -= sourceId
        prefs[Keys.selectedSources] = current
    }

    suspend fun setConnectionMode(mode: ConnectionMode) = context.espBridgeDataStore.edit {
        it[Keys.connectionMode] = mode.name
    }

    suspend fun setAutoConnect(enabled: Boolean) = context.espBridgeDataStore.edit {
        it[Keys.autoConnect] = enabled
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) = context.espBridgeDataStore.edit {
        it[Keys.cloudSync] = enabled
    }

    suspend fun setKeepBackgroundConnection(enabled: Boolean) = context.espBridgeDataStore.edit {
        it[Keys.keepBackgroundConnection] = enabled
    }

    suspend fun setAppTheme(theme: AppTheme) = context.espBridgeDataStore.edit {
        it[Keys.appTheme] = theme.name
    }

    suspend fun setTrustedDevice(address: String?, name: String?) = context.espBridgeDataStore.edit {
        if (address == null) {
            it.remove(Keys.trustedDeviceAddress)
            it.remove(Keys.trustedDeviceName)
        } else {
            it[Keys.trustedDeviceAddress] = address
            if (name != null) it[Keys.trustedDeviceName] = name else it.remove(Keys.trustedDeviceName)
        }
    }

    suspend fun setDeviceId(deviceId: String) = context.espBridgeDataStore.edit {
        it[Keys.deviceId] = deviceId
    }

    suspend fun setDemoSession(email: String?) = context.espBridgeDataStore.edit {
        it[Keys.demoLoggedIn] = email != null
        if (email != null) it[Keys.demoEmail] = email else it.remove(Keys.demoEmail)
    }

    suspend fun cacheWeather(temperatureC: Double, condition: String, location: String, updatedAt: Long) =
        context.espBridgeDataStore.edit {
            it[Keys.weatherTemperatureMilli] = (temperatureC * 1000).toInt()
            it[Keys.weatherCondition] = condition
            it[Keys.weatherLocation] = location
            it[Keys.weatherUpdatedAt] = updatedAt
        }

    suspend fun clearLocalSession() = context.espBridgeDataStore.edit {
        it.remove(Keys.demoLoggedIn)
        it.remove(Keys.demoEmail)
    }

    suspend fun setFirebaseDatabaseSecret(secret: String?) = context.espBridgeDataStore.edit {
        if (secret.isNullOrEmpty()) {
            it.remove(Keys.firebaseDatabaseSecret)
        } else {
            it[Keys.firebaseDatabaseSecret] = secret
        }
    }

    // Xiaozhi session methods
    suspend fun setOperatingMode(mode: String) = context.espBridgeDataStore.edit {
        it[Keys.operatingMode] = mode
    }

    suspend fun saveXiaozhiSession(
        token: String,
        refreshToken: String?,
        username: String,
        userId: Int?,
        role: String?,
        mcpConnected: Boolean,
        preview: String? = null
    ) = context.espBridgeDataStore.edit {
        it[Keys.xiaozhiAccessToken] = token
        if (refreshToken != null) it[Keys.xiaozhiRefreshToken] = refreshToken else it.remove(Keys.xiaozhiRefreshToken)
        it[Keys.xiaozhiUsername] = username
        if (userId != null) it[Keys.xiaozhiUserId] = userId else it.remove(Keys.xiaozhiUserId)
        if (role != null) it[Keys.xiaozhiRole] = role else it.remove(Keys.xiaozhiRole)
        it[Keys.xiaozhiMcpConnected] = mcpConnected
        if (preview != null) it[Keys.xiaozhiMcpTokenPreview] = preview else it.remove(Keys.xiaozhiMcpTokenPreview)
    }

    suspend fun setXiaozhiMcpConnected(connected: Boolean, preview: String? = null) = context.espBridgeDataStore.edit {
        it[Keys.xiaozhiMcpConnected] = connected
        if (preview != null) it[Keys.xiaozhiMcpTokenPreview] = preview
    }

    suspend fun clearXiaozhiSession() = context.espBridgeDataStore.edit {
        it.remove(Keys.xiaozhiAccessToken)
        it.remove(Keys.xiaozhiRefreshToken)
        it.remove(Keys.xiaozhiUsername)
        it.remove(Keys.xiaozhiUserId)
        it.remove(Keys.xiaozhiRole)
        it[Keys.xiaozhiMcpConnected] = false
        it.remove(Keys.xiaozhiMcpTokenPreview)
    }

    suspend fun saveChronosAlarms(alarms: List<ChronosAlarm>) = context.espBridgeDataStore.edit {
        val arr = JSONArray()
        alarms.take(8).forEach { a ->
            arr.put(JSONObject().apply {
                put("index", a.index)
                put("hour", a.hour)
                put("minute", a.minute)
                put("repeatMask", a.repeatMask)
                put("enabled", a.enabled)
            })
        }
        it[Keys.chronosAlarmsJson] = arr.toString()
    }

    suspend fun saveChronosQrLinks(links: List<ChronosQrLink>) = context.espBridgeDataStore.edit {
        val arr = JSONArray()
        links.take(9).forEach { q ->
            arr.put(JSONObject().apply {
                put("index", q.index)
                put("label", q.label)
                put("url", q.url)
            })
        }
        it[Keys.chronosQrLinksJson] = arr.toString()
    }

    suspend fun saveChronosContacts(contacts: List<ChronosContact>) = context.espBridgeDataStore.edit {
        val arr = JSONArray()
        contacts.take(255).forEach { c ->
            arr.put(JSONObject().apply {
                put("name", c.name)
                put("number", c.number)
                put("isSos", c.isSos)
            })
        }
        it[Keys.chronosContactsJson] = arr.toString()
    }

    suspend fun saveChronosWatchSettings(s: ChronosWatchSettings) = context.espBridgeDataStore.edit {
        val obj = JSONObject().apply {
            put("hour24", s.hour24)
            put("raiseToWake", s.raiseToWake)
            put("hourlyMeasurement", s.hourlyMeasurement)
            put("quietHoursEnabled", s.quietHoursEnabled)
            put("quietStartHour", s.quietStartHour)
            put("quietStartMinute", s.quietStartMinute)
            put("quietEndHour", s.quietEndHour)
            put("quietEndMinute", s.quietEndMinute)
            put("sleepEnabled", s.sleepEnabled)
            put("sleepStartHour", s.sleepStartHour)
            put("sleepStartMinute", s.sleepStartMinute)
            put("sleepEndHour", s.sleepEndHour)
            put("sleepEndMinute", s.sleepEndMinute)
            put("sedentaryEnabled", s.sedentaryEnabled)
            put("sedentaryStartHour", s.sedentaryStartHour)
            put("sedentaryStartMinute", s.sedentaryStartMinute)
            put("sedentaryEndHour", s.sedentaryEndHour)
            put("sedentaryEndMinute", s.sedentaryEndMinute)
            put("sedentaryIntervalMinutes", s.sedentaryIntervalMinutes)
            put("waterEnabled", s.waterEnabled)
            put("waterStartHour", s.waterStartHour)
            put("waterStartMinute", s.waterStartMinute)
            put("waterEndHour", s.waterEndHour)
            put("waterEndMinute", s.waterEndMinute)
            put("waterIntervalMinutes", s.waterIntervalMinutes)
            put("languageId", s.languageId)
            put("userAge", s.userAge)
            put("userHeightCm", s.userHeightCm)
            put("userWeightKg", s.userWeightKg)
            put("userStepLengthCm", s.userStepLengthCm)
            put("userStepTargetK", s.userStepTargetK)
            put("metricUnits", s.metricUnits)
            put("fahrenheit", s.fahrenheit)
            put("cameraReady", s.cameraReady)
        }
        it[Keys.chronosWatchSettingsJson] = obj.toString()
    }

    private fun decodeAlarms(raw: String?): List<ChronosAlarm> {
        if (raw.isNullOrBlank()) return ChronosDefaults.defaultAlarms
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChronosAlarm(
                    index = o.optInt("index", i),
                    hour = o.optInt("hour", 7),
                    minute = o.optInt("minute", 0),
                    repeatMask = o.optInt("repeatMask", 0x7F),
                    enabled = o.optBoolean("enabled", false)
                )
            }.ifEmpty { ChronosDefaults.defaultAlarms }
        }.getOrDefault(ChronosDefaults.defaultAlarms)
    }

    private fun decodeQrLinks(raw: String?): List<ChronosQrLink> {
        if (raw.isNullOrBlank()) return ChronosDefaults.defaultQrLinks
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChronosQrLink(
                    index = o.optInt("index", i),
                    label = o.optString("label", "QR ${i + 1}"),
                    url = o.optString("url", "")
                )
            }.ifEmpty { ChronosDefaults.defaultQrLinks }
        }.getOrDefault(ChronosDefaults.defaultQrLinks)
    }

    private fun decodeContacts(raw: String?): List<ChronosContact> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChronosContact(
                    name = o.optString("name", ""),
                    number = o.optString("number", ""),
                    isSos = o.optBoolean("isSos", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeWatchSettings(raw: String?): ChronosWatchSettings {
        if (raw.isNullOrBlank()) return ChronosWatchSettings()
        return runCatching {
            val o = JSONObject(raw)
            ChronosWatchSettings(
                hour24 = o.optBoolean("hour24", true),
                raiseToWake = o.optBoolean("raiseToWake", true),
                hourlyMeasurement = o.optBoolean("hourlyMeasurement", false),
                quietHoursEnabled = o.optBoolean("quietHoursEnabled", false),
                quietStartHour = o.optInt("quietStartHour", 22),
                quietStartMinute = o.optInt("quietStartMinute", 0),
                quietEndHour = o.optInt("quietEndHour", 7),
                quietEndMinute = o.optInt("quietEndMinute", 0),
                sleepEnabled = o.optBoolean("sleepEnabled", false),
                sleepStartHour = o.optInt("sleepStartHour", 23),
                sleepStartMinute = o.optInt("sleepStartMinute", 0),
                sleepEndHour = o.optInt("sleepEndHour", 6),
                sleepEndMinute = o.optInt("sleepEndMinute", 30),
                sedentaryEnabled = o.optBoolean("sedentaryEnabled", false),
                sedentaryStartHour = o.optInt("sedentaryStartHour", 9),
                sedentaryStartMinute = o.optInt("sedentaryStartMinute", 0),
                sedentaryEndHour = o.optInt("sedentaryEndHour", 18),
                sedentaryEndMinute = o.optInt("sedentaryEndMinute", 0),
                sedentaryIntervalMinutes = o.optInt("sedentaryIntervalMinutes", 60),
                waterEnabled = o.optBoolean("waterEnabled", false),
                waterStartHour = o.optInt("waterStartHour", 8),
                waterStartMinute = o.optInt("waterStartMinute", 0),
                waterEndHour = o.optInt("waterEndHour", 20),
                waterEndMinute = o.optInt("waterEndMinute", 0),
                waterIntervalMinutes = o.optInt("waterIntervalMinutes", 120),
                languageId = o.optInt("languageId", 1),
                userAge = o.optInt("userAge", 25),
                userHeightCm = o.optInt("userHeightCm", 170),
                userWeightKg = o.optInt("userWeightKg", 65),
                userStepLengthCm = o.optInt("userStepLengthCm", 70),
                userStepTargetK = o.optInt("userStepTargetK", 8),
                metricUnits = o.optBoolean("metricUnits", true),
                fahrenheit = o.optBoolean("fahrenheit", false),
                cameraReady = o.optBoolean("cameraReady", false)
            )
        }.getOrDefault(ChronosWatchSettings())
    }
}
