package com.irsyadlabs.espbridge.core.model

data class ChronosAlarm(
    val index: Int,
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatMask: Int = 0x7F,
    val enabled: Boolean = false
)

data class ChronosQrLink(
    val index: Int,
    val label: String,
    val url: String
)

data class ChronosContact(
    val name: String,
    val number: String,
    val isSos: Boolean = false
)

data class ChronosWatchSettings(
    val hour24: Boolean = true,
    val raiseToWake: Boolean = true,
    val hourlyMeasurement: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0,
    val sleepEnabled: Boolean = false,
    val sleepStartHour: Int = 23,
    val sleepStartMinute: Int = 0,
    val sleepEndHour: Int = 6,
    val sleepEndMinute: Int = 30,
    val sedentaryEnabled: Boolean = false,
    val sedentaryStartHour: Int = 9,
    val sedentaryStartMinute: Int = 0,
    val sedentaryEndHour: Int = 18,
    val sedentaryEndMinute: Int = 0,
    val sedentaryIntervalMinutes: Int = 60,
    val waterEnabled: Boolean = false,
    val waterStartHour: Int = 8,
    val waterStartMinute: Int = 0,
    val waterEndHour: Int = 20,
    val waterEndMinute: Int = 0,
    val waterIntervalMinutes: Int = 120,
    val languageId: Int = 1,
    val userAge: Int = 25,
    val userHeightCm: Int = 170,
    val userWeightKg: Int = 65,
    val userStepLengthCm: Int = 70,
    val userStepTargetK: Int = 8,
    val metricUnits: Boolean = true,
    val fahrenheit: Boolean = false,
    val cameraReady: Boolean = false
)

data class ChronosWatchBattery(
    val level: Int,
    val charging: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ChronosDailyWeather(
    val temp: Int,
    val high: Int,
    val low: Int,
    val condition: String
)

data class ChronosHourlyWeather(
    val hour: Int,
    val temp: Int,
    val windKmh: Int,
    val humidity: Int,
    val uv: Int,
    val condition: String
)

object ChronosDefaults {
    val defaultAlarms: List<ChronosAlarm> = (0 until 8).map { idx ->
        ChronosAlarm(index = idx, hour = 6 + idx.coerceAtMost(3), minute = 0, repeatMask = 0x7F, enabled = false)
    }

    val defaultQrLinks: List<ChronosQrLink> = listOf(
        ChronosQrLink(0, "Chronos", "https://chronos.ke/"),
        ChronosQrLink(1, "Wechat", "https://github.com/Franklnir/Chronchi"),
        ChronosQrLink(2, "Facebook", "https://facebook.com"),
        ChronosQrLink(3, "QQ", "https://xiaozhiscig.biz.id"),
        ChronosQrLink(4, "X (Twitter)", "https://x.com"),
        ChronosQrLink(5, "Whatsapp", "https://wa.me/"),
        ChronosQrLink(6, "Wechat Pay", ""),
        ChronosQrLink(7, "Alipay", ""),
        ChronosQrLink(8, "Paypal", "")
    )
}
