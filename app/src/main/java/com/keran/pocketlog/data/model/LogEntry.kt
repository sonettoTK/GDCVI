package com.keran.pocketlog.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class LogEntry(
    val id: Long = generateId(),
    val timestamp: Long = System.currentTimeMillis(),
    val message: String,
    val type: LogType = LogType.INFO
) {
    val formattedTime: String
        get() = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
    
    companion object {
        private val idGenerator = AtomicLong(0)
        
        private fun generateId(): Long {
            return System.currentTimeMillis() * 1000 + idGenerator.incrementAndGet()
        }
    }
}

enum class LogType {
    INFO,
    SUCCESS,
    ERROR,
    WARNING
}
