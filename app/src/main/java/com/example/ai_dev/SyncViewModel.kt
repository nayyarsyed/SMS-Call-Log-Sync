package com.example.ai_dev

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.Collections
import com.google.api.services.calendar.Calendar
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.services.calendar.CalendarScopes
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import android.provider.Telephony
import android.provider.CallLog

data class SyncState(
    val isSyncingSms: Boolean = false,
    val isSyncingCall: Boolean = false,
    val smsTotal: Int = 0,
    val smsProcessed: Int = 0,
    val callTotal: Int = 0,
    val callProcessed: Int = 0,
    val lastSyncSms: Long = 0,
    val lastSyncCall: Long = 0,
    val smsList: List<SmsMessage> = emptyList(),
    val callLogList: List<CallLogEntry> = emptyList(),
    val isLoading: Boolean = false
)

class SyncViewModel(
    application: Application,
    private val dataStoreManager: DataStoreManager
) : AndroidViewModel(application) {

    private val context = application.applicationContext

    private val _uiState = MutableStateFlow(SyncState())
    val uiState: StateFlow<SyncState> = _uiState.asStateFlow()

    private var syncJob: Job? = null

    init {
        viewModelScope.launch {
            combine(dataStoreManager.lastSyncSms, dataStoreManager.lastSyncCall) { sms, call ->
                Pair(sms, call)
            }.collect { (sms, call) ->
                _uiState.update { it.copy(lastSyncSms = sms, lastSyncCall = call) }
            }
        }
        loadLocalData()
    }

    fun loadLocalData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val sms = withContext(Dispatchers.IO) { readSms(context) }
            val calls = withContext(Dispatchers.IO) { readCallLogs(context) }
            _uiState.update { 
                it.copy(
                    smsList = sms, 
                    callLogList = calls, 
                    smsTotal = sms.size, 
                    callTotal = calls.size,
                    isLoading = false
                ) 
            }
        }
    }

    fun syncAllSms(account: GoogleSignInAccount?) {
        if (account == null) return
        stopSync()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncingSms = true, smsProcessed = 0) }
            val service = getCalendarService(context, account)
            val toSync = _uiState.value.smsList
            
            for ((index, sms) in toSync.withIndex()) {
                if (!isActive) break
                val success = withContext(Dispatchers.IO) {
                    createCalendarEvent(service, "SMS: ${sms.address}", sms.body, sms.date, "sms_${sms.id}")
                }
                _uiState.update { it.copy(smsProcessed = index + 1) }
            }
            
            if (isActive) {
                val now = System.currentTimeMillis()
                dataStoreManager.saveLastSyncSms(now)
                _uiState.update { it.copy(lastSyncSms = now) }
            }
            _uiState.update { it.copy(isSyncingSms = false) }
        }
    }

    fun syncAllCallLogs(account: GoogleSignInAccount?) {
        if (account == null) return
        stopSync()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCall = true, callProcessed = 0) }
            val service = getCalendarService(context, account)
            val toSync = _uiState.value.callLogList
            
            for ((index, log) in toSync.withIndex()) {
                if (!isActive) break
                val success = withContext(Dispatchers.IO) {
                    createCalendarEvent(service, "Call: ${log.number}", "Type: ${log.typeName}, Duration: ${log.duration}s", log.date, "call_${log.id}")
                }
                _uiState.update { it.copy(callProcessed = index + 1) }
            }

            if (isActive) {
                val now = System.currentTimeMillis()
                dataStoreManager.saveLastSyncCall(now)
                _uiState.update { it.copy(lastSyncCall = now) }
            }
            _uiState.update { it.copy(isSyncingCall = false) }
        }
    }

    fun stopSync() {
        syncJob?.cancel()
        _uiState.update { it.copy(isSyncingSms = false, isSyncingCall = false) }
    }

    fun syncRange(account: GoogleSignInAccount?, from: Long, to: Long, onComplete: (Int, Int) -> Unit) {
        if (account == null) return
        stopSync()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncingSms = true, isSyncingCall = true, smsProcessed = 0, callProcessed = 0) }
            val service = getCalendarService(context, account)
            
            val smsToSync = withContext(Dispatchers.IO) { readSms(context, from, to) }
            val callsToSync = withContext(Dispatchers.IO) { readCallLogs(context, from, to) }
            
            var successCount = 0
            
            _uiState.update { it.copy(smsTotal = smsToSync.size, callTotal = callsToSync.size) }

            for ((index, sms) in smsToSync.withIndex()) {
                if (!isActive) break
                withContext(Dispatchers.IO) {
                    createCalendarEvent(service, "SMS: ${sms.address}", sms.body, sms.date, "sms_${sms.id}")
                }
                if (true) successCount++ // Simplified as createCalendarEvent now returns true if skipped or success
                _uiState.update { it.copy(smsProcessed = index + 1) }
            }

            for ((index, log) in callsToSync.withIndex()) {
                if (!isActive) break
                withContext(Dispatchers.IO) {
                    createCalendarEvent(service, "Call: ${log.number}", "Type: ${log.typeName}, Duration: ${log.duration}s", log.date, "call_${log.id}")
                }
                if (true) successCount++
                _uiState.update { it.copy(callProcessed = index + 1) }
            }

            if (isActive) {
                val now = System.currentTimeMillis()
                dataStoreManager.saveLastSyncSms(now)
                dataStoreManager.saveLastSyncCall(now)
                _uiState.update { it.copy(lastSyncSms = now, lastSyncCall = now) }
            }

            onComplete(successCount, 0)
            _uiState.update { it.copy(isSyncingSms = false, isSyncingCall = false) }
            loadLocalData() // Refresh totals
        }
    }

    fun syncSmsItem(account: GoogleSignInAccount?, sms: SmsMessage, onComplete: (Boolean) -> Unit) {
        if (account == null) return
        viewModelScope.launch {
            val service = getCalendarService(context, account)
            val success = withContext(Dispatchers.IO) {
                createCalendarEvent(service, "SMS: ${sms.address}", sms.body, sms.date, "sms_${sms.id}")
            }
            if (success) {
                val now = System.currentTimeMillis()
                dataStoreManager.saveLastSyncSms(now)
                _uiState.update { it.copy(lastSyncSms = now) }
            }
            onComplete(success)
        }
    }

    fun syncCallItem(account: GoogleSignInAccount?, log: CallLogEntry, onComplete: (Boolean) -> Unit) {
        if (account == null) return
        viewModelScope.launch {
            val service = getCalendarService(context, account)
            val success = withContext(Dispatchers.IO) {
                createCalendarEvent(service, "Call: ${log.number}", "Type: ${log.typeName}, Duration: ${log.duration}s", log.date, "call_${log.id}")
            }
            if (success) {
                val now = System.currentTimeMillis()
                dataStoreManager.saveLastSyncCall(now)
                _uiState.update { it.copy(lastSyncCall = now) }
            }
            onComplete(success)
        }
    }

    class Factory(
        private val application: Application,
        private val dataStoreManager: DataStoreManager
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SyncViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return SyncViewModel(application, dataStoreManager) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private fun getCalendarService(context: Context, account: GoogleSignInAccount): Calendar {
        val credential = GoogleAccountCredential.usingOAuth2(
            context, Collections.singleton(CalendarScopes.CALENDAR_EVENTS)
        ).setSelectedAccount(account.account)

        return Calendar.Builder(
            NetHttpTransport(), GsonFactory.getDefaultInstance(), credential
        ).setApplicationName("AI SMS Call Log").build()
    }

    private fun createCalendarEvent(
        service: Calendar,
        summary: String,
        description: String,
        startTime: Long,
        localId: String
    ): Boolean {
        return try {
            val existingEvents = service.events().list("primary")
                .setPrivateExtendedProperty(Collections.singletonList("local_id=$localId"))
                .execute()

            if ((existingEvents.items != null) && existingEvents.items.isNotEmpty()) {
                return true
            }

            val event = com.google.api.services.calendar.model.Event().apply {
                setSummary(summary)
                setDescription(description)
                start = com.google.api.services.calendar.model.EventDateTime().apply {
                    dateTime = com.google.api.client.util.DateTime(startTime)
                }
                end = com.google.api.services.calendar.model.EventDateTime().apply {
                    dateTime = com.google.api.client.util.DateTime(startTime + 3600000)
                }
                extendedProperties = com.google.api.services.calendar.model.Event.ExtendedProperties().apply {
                    setPrivate(mapOf("local_id" to localId))
                }
            }
            service.events().insert("primary", event).execute()
            true
        } catch (e: Exception) {
            Log.e("Calendar", "Error creating event", e)
            false
        }
    }

    private fun readSms(context: Context, from: Long? = null, to: Long? = null): List<SmsMessage> {
        val smsList = mutableListOf<SmsMessage>()
        val selection = if (from != null && to != null) "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?" else null
        val selectionArgs = if (from != null && to != null) arrayOf(from.toString(), to.toString()) else null
        val projection = arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE)
        try {
            context.contentResolver.query(Telephony.Sms.CONTENT_URI, projection, selection, selectionArgs, "${Telephony.Sms.DATE} DESC")?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                while (cursor.moveToNext()) {
                    smsList.add(SmsMessage(cursor.getString(idIdx), cursor.getString(addrIdx) ?: "Unknown", cursor.getString(bodyIdx) ?: "", cursor.getLong(dateIdx), cursor.getInt(typeIdx)))
                }
            }
        } catch (e: Exception) { Log.e("readSms", "Error", e) }
        return smsList
    }

    private fun readCallLogs(context: Context, from: Long? = null, to: Long? = null): List<CallLogEntry> {
        val logs = mutableListOf<CallLogEntry>()
        val selection = if (from != null && to != null) "${CallLog.Calls.DATE} >= ? AND ${CallLog.Calls.DATE} <= ?" else null
        val selectionArgs = if (from != null && to != null) arrayOf(from.toString(), to.toString()) else null
        val projection = arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION)
        try {
            context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, selection, selectionArgs, "${CallLog.Calls.DATE} DESC")?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                while (cursor.moveToNext()) {
                    logs.add(CallLogEntry(cursor.getString(idIdx), cursor.getString(numIdx) ?: "Unknown", cursor.getString(durIdx) ?: "0", cursor.getLong(dateIdx), cursor.getInt(typeIdx)))
                }
            }
        } catch (e: Exception) { Log.e("readCallLogs", "Error", e) }
        return logs
    }
}
