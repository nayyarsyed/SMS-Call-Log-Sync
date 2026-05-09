package com.example.ai_dev

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Bundle
import android.provider.CallLog
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai_dev.ui.theme.AI_DEVTheme
import android.util.Log
import android.widget.Toast
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.calendar.Calendar
import com.google.api.services.calendar.CalendarScopes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.*
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AI_DEVTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    
    if (isPreview) {
        MainScreenPreviewContent()
        return
    }

    val application = context.applicationContext as android.app.Application
    val dataStoreManager = remember { DataStoreManager(context) }
    val viewModel: SyncViewModel = viewModel(
        factory = SyncViewModel.Factory(application, dataStoreManager)
    )
    val uiState by viewModel.uiState.collectAsState()

    val selectedTab = remember { mutableIntStateOf(0) }
    val tabs = listOf("SMS", "Calls")
    val scope = rememberCoroutineScope()

    val googleAccount = remember { mutableStateOf(GoogleSignIn.getLastSignedInAccount(context)) }
    val showSyncRangeDialog = remember { mutableStateOf(false) }

    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestProfile()
        .requestScopes(Scope(CalendarScopes.CALENDAR_EVENTS))
        .build()
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            googleAccount.value = task.getResult(ApiException::class.java)
        } catch (e: ApiException) {
            Log.e("Auth", "Sign in failed: ${e.statusCode}")
            Toast.makeText(context, "Sign in failed: ${e.statusCode}", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionsToRequest = arrayOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.READ_CALL_LOG
    )

    val permissionsGranted = remember { mutableStateOf(false) }
    val showDisclosure = remember { mutableStateOf(false) }

    // Check permissions initial state
    LaunchedEffect(Unit) {
        val allGranted = permissionsToRequest.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        permissionsGranted.value = allGranted
        if (!allGranted) {
            showDisclosure.value = true
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val allGranted = perms.values.all { it }
        permissionsGranted.value = allGranted
        if (!allGranted) {
            Toast.makeText(context, "Permissions are required to display SMS and Call Logs", Toast.LENGTH_LONG).show()    
        } else {
            viewModel.loadLocalData()
        }
    }

    if (showDisclosure.value && !permissionsGranted.value) {
        AlertDialog(
            onDismissRequest = { /* Prevent dismissal without choice */ },
            title = { Text("Permissions Required") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("This application requires access to your SMS messages and Call Logs:", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("• SMS Display: Read your text messages to display them in a unified interface", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("• Call Log Display: Read your call history to show in the app", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("• Calendar Sync: Optionally sync SMS and call logs to Google Calendar (requires sign-in)", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Privacy:", style = MaterialTheme.typography.titleSmall)
                    Text("Your data is processed locally. Data is ONLY sent to Google Calendar when you explicitly use the Sync feature.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showDisclosure.value = false
                    launcher.launch(permissionsToRequest)
                }) {
                    Text("Grant Permissions")
                }
            },
            dismissButton = {
                TextButton(onClick = { (context as? Activity)?.finish() }) {
                    Text("Exit App")
                }
            }
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }

    if (permissionsGranted.value) {
        @OptIn(ExperimentalMaterial3Api::class)
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("AI SMS & Call Log")
                                if (googleAccount.value != null) {
                                    Text(
                                        text = googleAccount.value?.email ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        actions = {
                            if (googleAccount.value != null) {
                                IconButton(onClick = {
                                    showSyncRangeDialog.value = true
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Sync Range")
                                }
                                IconButton(onClick = {
                                    googleSignInClient.signOut().addOnCompleteListener {
                                        googleAccount.value = null
                                        Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign Out")
                                }
                            } else {
                                Button(onClick = {
                                    signInLauncher.launch(googleSignInClient.signInIntent)
                                }) {
                                    Text("Sign In")
                                }
                            }
                        }
                    )
                    SecondaryTabRow(selectedTabIndex = selectedTab.intValue) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab.intValue == index,
                                onClick = { selectedTab.intValue = index },
                                text = { Text(title) },
                                icon = {
                                    when (index) {
                                        0 -> Icon(Icons.Default.Email, contentDescription = null)
                                        1 -> Icon(Icons.Default.Call, contentDescription = null)
                                    }
                                }
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (googleAccount.value != null) {
                    SyncDashboard(
                        state = uiState,
                        onSyncSms = { viewModel.syncAllSms(googleAccount.value) },
                        onSyncCalls = { viewModel.syncAllCallLogs(googleAccount.value) },
                        onStop = { viewModel.stopSync() }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab.intValue) {
                    0 -> SmsTab(
                        smsList = uiState.smsList,
                        isLoading = uiState.isLoading,
                        googleAccount = googleAccount.value,
                        onSyncItem = { sms -> 
                            viewModel.syncSmsItem(googleAccount.value, sms) { success ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(if (success) "Synced" else "Failed")
                                }
                            }
                        }
                    )
                    1 -> CallLogTab(
                        callLogs = uiState.callLogList,
                        isLoading = uiState.isLoading,
                        googleAccount = googleAccount.value,
                        onSyncItem = { log ->
                            viewModel.syncCallItem(googleAccount.value, log) { success ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(if (success) "Synced" else "Failed")
                                }
                            }
                        }
                    )
                }
            }
        }

        if (showSyncRangeDialog.value && googleAccount.value != null) {
            SyncRangeDialog(
                onDismiss = { showSyncRangeDialog.value = false },
                onSync = { from, to ->
                    showSyncRangeDialog.value = false
                    viewModel.syncRange(googleAccount.value, from, to) { successCount, failCount ->
                        scope.launch {
                            snackbarHostState.showSnackbar("Synced $successCount items ($failCount failed)")
                        }
                    }
                }
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Permissions Required", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(16.dp))
                Text("Please grant permission to view SMS and Call Logs", style = MaterialTheme.typography.bodyMedium)    
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = {
                    launcher.launch(permissionsToRequest)
                }) {
                    Text("Request Permissions")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncRangeDialog(onDismiss: () -> Unit, onSync: (Long, Long) -> Unit) {
    val fromDate = remember { mutableLongStateOf(System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L) }
    val toDate = remember { mutableLongStateOf(System.currentTimeMillis()) }

    val datePickerStateFrom = rememberDatePickerState(initialSelectedDateMillis = fromDate.longValue)
    val datePickerStateTo = rememberDatePickerState(initialSelectedDateMillis = toDate.longValue)
    val showFromPicker = remember { mutableStateOf(false) }
    val showToPicker = remember { mutableStateOf(false) }

    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sync Range") },
        text = {
            Column {
                Text("Select date range to sync SMS and Call Logs to Calendar.")
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(onClick = { showFromPicker.value = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("From: ${sdf.format(Date(fromDate.longValue))}")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { showToPicker.value = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("To: ${sdf.format(Date(toDate.longValue))}")
                }
                if (fromDate.longValue > toDate.longValue) {
                    Text(
                        "Warning: 'From' date is after 'To' date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSync(fromDate.longValue, toDate.longValue) },
                enabled = fromDate.longValue <= toDate.longValue
            ) {
                Text("Sync Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showFromPicker.value) {
        DatePickerDialog(
            onDismissRequest = { showFromPicker.value = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerStateFrom.selectedDateMillis?.let { fromDate.longValue = it }
                    showFromPicker.value = false
                }) { Text("OK") }
            }
        ) {
            DatePicker(state = datePickerStateFrom)
        }
    }

    if (showToPicker.value) {
        DatePickerDialog(
            onDismissRequest = { showToPicker.value = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerStateTo.selectedDateMillis?.let { toDate.longValue = it }
                    showToPicker.value = false
                }) { Text("OK") }
            }
        ) {
            DatePicker(state = datePickerStateTo)
        }
    }
}

@Composable
fun SmsTab(
    smsList: List<SmsMessage>,
    isLoading: Boolean,
    googleAccount: GoogleSignInAccount?,
    onSyncItem: (SmsMessage) -> Unit
) {
    val scope = rememberCoroutineScope()
    val filterType = remember { mutableIntStateOf(0) } // 0: All, 1: Received, 2: Sent, 3: Draft
    val listState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (smsList.isEmpty()) {
            Text("No SMS messages found", modifier = Modifier.align(Alignment.Center))
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(selected = filterType.intValue == 0, onClick = { filterType.intValue = 0 }, label = { Text("All") })
                    FilterChip(selected = filterType.intValue == 1, onClick = { filterType.intValue = 1 }, label = { Text("Received") })
                    FilterChip(selected = filterType.intValue == 2, onClick = { filterType.intValue = 2 }, label = { Text("Sent") })
                    FilterChip(selected = filterType.intValue == 3, onClick = { filterType.intValue = 3 }, label = { Text("Draft") })
                }

                val filteredSms = if (filterType.intValue == 0) smsList else smsList.filter { it.type == filterType.intValue }

                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(filteredSms) { sms ->
                            SmsItem(sms, googleAccount) {
                                onSyncItem(sms)
                            }
                            HorizontalDivider()
                        }
                    }

                    FastScrollbar(
                        state = listState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 4.dp)
                    )
                }
            }

            FloatingActionButton(
                onClick = {
                    scope.launch {
                        listState.animateScrollToItem(0)
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top")
            }
        }
    }
}

@Composable
fun SmsItem(sms: SmsMessage, googleAccount: GoogleSignInAccount?, onSync: () -> Unit) {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    Column(modifier = Modifier.padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "From/To: ${sms.address}", style = MaterialTheme.typography.titleMedium)
            if (googleAccount != null) {
                IconButton(onClick = onSync) {
                    Icon(Icons.Default.DateRange, contentDescription = "Sync to Calendar")
                }
            }
        }
        Text(text = "Type: ${sms.typeName}")
        Text(text = "Date: ${sdf.format(Date(sms.date))}")
        Text(text = sms.body, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun CallLogTab(
    callLogs: List<CallLogEntry>,
    isLoading: Boolean,
    googleAccount: GoogleSignInAccount?,
    onSyncItem: (CallLogEntry) -> Unit
) {
    val scope = rememberCoroutineScope()
    val selectedFilters = remember { mutableStateOf(setOf(1, 2, 3)) } // Incoming, Outgoing, Missed
    val listState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (callLogs.isEmpty()) {
            Text("No call logs found", modifier = Modifier.align(Alignment.Center))
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(selected = selectedFilters.value.contains(CallLog.Calls.INCOMING_TYPE), onClick = {
                        selectedFilters.value = if (selectedFilters.value.contains(CallLog.Calls.INCOMING_TYPE)) selectedFilters.value - CallLog.Calls.INCOMING_TYPE else selectedFilters.value + CallLog.Calls.INCOMING_TYPE
                    }, label = { Text("Incoming") })
                    FilterChip(selected = selectedFilters.value.contains(CallLog.Calls.OUTGOING_TYPE), onClick = {
                        selectedFilters.value = if (selectedFilters.value.contains(CallLog.Calls.OUTGOING_TYPE)) selectedFilters.value - CallLog.Calls.OUTGOING_TYPE else selectedFilters.value + CallLog.Calls.OUTGOING_TYPE
                    }, label = { Text("Dialled") })
                    FilterChip(selected = selectedFilters.value.contains(CallLog.Calls.MISSED_TYPE), onClick = {
                        selectedFilters.value = if (selectedFilters.value.contains(CallLog.Calls.MISSED_TYPE)) selectedFilters.value - CallLog.Calls.MISSED_TYPE else selectedFilters.value + CallLog.Calls.MISSED_TYPE
                    }, label = { Text("Missed") })
                }

                val filteredLogs = callLogs.filter { selectedFilters.value.contains(it.type) }

                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(filteredLogs) { log ->
                            CallLogItem(log, googleAccount) {
                                onSyncItem(log)
                            }
                            HorizontalDivider()
                        }
                    }

                    FastScrollbar(
                        state = listState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 4.dp)
                    )
                }
            }

            FloatingActionButton(
                onClick = {
                    scope.launch {
                        listState.animateScrollToItem(0)
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll to Top")
            }
        }
    }
}

@Composable
fun CallLogItem(log: CallLogEntry, googleAccount: GoogleSignInAccount?, onSync: () -> Unit) {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    Column(modifier = Modifier.padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "Number: ${log.number}", style = MaterialTheme.typography.titleMedium)
            if (googleAccount != null) {
                IconButton(onClick = onSync) {
                    Icon(Icons.Default.DateRange, contentDescription = "Sync to Calendar")
                }
            }
        }
        Text(text = "Type: ${log.typeName}")
        Text(text = "Date: ${sdf.format(Date(log.date))}")
        Text(text = "Duration: ${log.duration}s")
    }
}

@Composable
fun SyncDashboard(
    state: SyncState,
    onSyncSms: () -> Unit,
    onSyncCalls: () -> Unit,
    onStop: () -> Unit
) {
    val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SMS Sync", style = MaterialTheme.typography.titleSmall)
                    Text("Total: ${state.smsTotal} | Progress: ${state.smsProcessed}", style = MaterialTheme.typography.bodySmall)
                    Text("S: ${if (state.lastSyncSms > 0) sdf.format(Date(state.lastSyncSms)) else "Never"}", style = MaterialTheme.typography.labelSmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Call Sync", style = MaterialTheme.typography.titleSmall)
                    Text("Total: ${state.callTotal} | Progress: ${state.callProcessed}", style = MaterialTheme.typography.bodySmall)
                    Text("C: ${if (state.lastSyncCall > 0) sdf.format(Date(state.lastSyncCall)) else "Never"}", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (state.isSyncingSms || state.isSyncingCall) {
                val progress = if (state.isSyncingSms) {
                    if (state.smsTotal > 0) state.smsProcessed.toFloat() / state.smsTotal else 0f
                } else {
                    if (state.callTotal > 0) state.callProcessed.toFloat() / state.callTotal else 0f
                }
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onStop, 
                    modifier = Modifier.fillMaxWidth(), 
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Stop Sync")
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSyncSms, modifier = Modifier.weight(1f)) {
                        Text("Sync All SMS")
                    }
                    Button(onClick = onSyncCalls, modifier = Modifier.weight(1f)) {
                        Text("Sync All Calls")
                    }
                }
            }
        }
    }
}

@Composable
fun FastScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var scrollbarHeight by remember { mutableIntStateOf(0) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val totalItems = state.layoutInfo.totalItemsCount
    if (totalItems <= 0) return

    val visibleItems = state.layoutInfo.visibleItemsInfo.size
    if (visibleItems >= totalItems) return

    val firstVisibleItem = state.firstVisibleItemIndex
    val scrollPercent = firstVisibleItem.toFloat() / (totalItems - visibleItems).coerceAtLeast(1)

    Box(
        modifier = modifier
            .width(32.dp)
            .onGloballyPositioned { scrollbarHeight = it.size.height }
            .pointerInput(totalItems, scrollbarHeight) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        val y = change.position.y
                        val newPercent = (y / scrollbarHeight).coerceIn(0f, 1f)
                        val targetIndex = (newPercent * totalItems).toInt().coerceIn(0, totalItems - 1)
                        scope.launch {
                            state.scrollToItem(targetIndex)
                        }
                    }
                )
            }
    ) {
        // Track
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .width(4.dp)
                .align(Alignment.Center),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
            shape = RoundedCornerShape(2.dp)
        ) {}

        // Thumb
        val thumbHeight = (scrollbarHeight * (visibleItems.toFloat() / totalItems)).coerceAtLeast(40f)
        val thumbOffset = (scrollbarHeight - thumbHeight) * scrollPercent

        Box(
            modifier = Modifier
                .offset(y = (thumbOffset / LocalContext.current.resources.displayMetrics.density).dp)
                .height((thumbHeight / LocalContext.current.resources.displayMetrics.density).dp)
                .width(if (isPressed) 12.dp else 8.dp)
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isPressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
        )
    }
}

@Composable
fun MainScreenPreviewContent() {
    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            CenterAlignedTopAppBar(
                title = { Text("AI SMS & Call Log (Preview)") }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Email,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "Main Screen Preview",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    "Real data is hidden in Preview mode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Main Screen Preview")
@Composable
fun MainScreenPreview() {
    AI_DEVTheme {
        MainScreen()
    }
}
