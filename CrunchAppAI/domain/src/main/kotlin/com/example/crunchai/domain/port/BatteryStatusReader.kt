package com.example.crunchai.domain.port

/** Заряд и признак зарядки. Реализация читает BatteryManager, domain этого не знает. */
data class BatteryStatus(
    val percent: Int,
    val charging: Boolean,
)

fun interface BatteryStatusReader {
    fun read(): BatteryStatus

    companion object {
        val Unknown = BatteryStatusReader { BatteryStatus(percent = 87, charging = true) }
    }
}
