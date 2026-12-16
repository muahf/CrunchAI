package com.crunchai.data.hardware

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.crunchai.domain.port.BatteryStatus
import com.example.crunchai.domain.port.BatteryStatusReader
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidBatteryStatusReader
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BatteryStatusReader {
        override fun read(): BatteryStatus {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 87
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging =
                status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryStatus(percent = percent, charging = charging)
        }
    }
