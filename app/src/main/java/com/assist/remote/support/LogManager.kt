package com.assist.remote.support

import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.*

enum class LogType {
    INFO, SUCCESS, ERROR, NETWORK, WEBRTC
}

data class LogEntry(
    val timestamp: String,
    val tag: String,
    val message: String,
    val type: LogType
)

object LogManager {
    private val _logs = mutableStateListOf<LogEntry>()
    val logs: List<LogEntry> get() = _logs

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    fun addLog(tag: String, message: String, type: LogType = LogType.INFO) {
        val entry = LogEntry(
            timestamp = timeFormat.format(Date()),
            tag = tag,
            message = message,
            type = type
        )
        _logs.add(entry)
        
        // Also log to system Logcat for backup
        when (type) {
            LogType.ERROR -> android.util.Log.e(tag, message)
            else -> android.util.Log.d(tag, message)
        }
    }

    fun clear() {
        _logs.clear()
    }
}
