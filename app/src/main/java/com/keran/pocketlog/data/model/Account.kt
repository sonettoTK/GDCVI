package com.keran.pocketlog.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

data class Address(
    val sf: String = "",    // 省份
    val shi: String = "",   // 城市
    val xian: String = "",  // 区县
    val xxdz: String = ""   // 详细地址
)

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey
    val id: String = java.util.UUID.randomUUID().toString(),
    val username: String = "",
    val password: String = "",
    val note: String = "", // 备注
    @Embedded
    val address: Address = Address(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val lastCheckInTime: String = "从未执行",
    val checkInCount: String = "0",
    val status: AccountStatus = AccountStatus.IDLE
)

enum class AccountStatus {
    IDLE,
    RUNNING,
    SUCCESS,
    FAILURE,
    ERROR
}

data class AppConfig(
    val offsetRange: Double = 0.0030,
    val maxWorkers: Int = 3,
    val todaySuccessCount: Int = 0,
    val lastResetDate: String = "", // yyyy-MM-dd
    val autoCheckInEnabled: Boolean = false,
    val autoCheckInTime: String = "07:00", // HH:mm
    val isCustomDelayEnabled: Boolean = false,
    val customDelayMinutes: Int = 0,
    val isRandomDelayEnabled: Boolean = false,
    val isKeepAliveEnabled: Boolean = false,
    val isHideBackgroundCardEnabled: Boolean = false,
    val nextScheduledCheckInTime: Long = 0L, // 下一次定时签到的时间戳，用于看门狗检查
    val randomDelayMillis: Long = 0L // 持久化的随机延迟值（毫秒），确保冷启动后签到时间不变
)
