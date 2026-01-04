package com.keran.pocketlog.data.service

import com.keran.pocketlog.data.model.LogType

interface Logger {
    fun log(message: String, type: LogType = LogType.INFO)
}
