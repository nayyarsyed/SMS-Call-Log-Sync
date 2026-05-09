package com.example.ai_dev

data class SmsMessage(
    val id: String,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int // 1: Received, 2: Sent, 3: Draft, etc.
) {
    val typeName: String
        get() = when (type) {
            1 -> "Received"
            2 -> "Sent"
            3 -> "Draft"
            else -> "Unknown"
        }
}

data class CallLogEntry(
    val id: String,
    val number: String,
    val duration: String,
    val date: Long,
    val type: Int // Incoming, Outgoing, Missed, etc.
) {
    val typeName: String
        get() = when (type) {
            1 -> "Incoming"
            2 -> "Outgoing"
            3 -> "Missed"
            4 -> "Voicemail"
            5 -> "Rejected"
            6 -> "Blocked"
            else -> "Unknown"
        }
}

data class CalendarEvent(
    val id: String,
    val summary: String,
    val description: String?,
    val startTime: Long,
    val endTime: Long,
    val location: String?
)
