# Testing Guide - AI SMS & Call Log App (April Clean Build)

## What Was Fixed
This is a **clean restoration** of the app from May. All recent May changes have been reverted. The code now focuses on:
- ✅ Clean permission flow with proper disclosure
- ✅ Correct data loading from SMS and Call Logs
- ✅ Fixed coroutine handling in LaunchedEffect
- ✅ Proper error handling with try-catch blocks
- ✅ Empty state messages when no data found

## Step 1: Grant Permissions via ADB

Before running the app, you **MUST** grant permissions manually:

```bash
adb shell pm grant com.example.ai_dev android.permission.READ_SMS
adb shell pm grant com.example.ai_dev android.permission.READ_CALL_LOG
```

## Step 2: Launch the App

1. Open Android Studio
2. Select your device/emulator
3. Click **Run** (or press Shift+F10)
4. Wait for the app to compile and install

## Step 3: First Launch - Permission Disclosure

When the app starts:
1. You'll see a **"Permissions Required"** dialog
2. Review the disclosure about SMS and Call Log access
3. Click **"Grant Permissions"** button
4. System shows standard Android permissions dialog
5. Grant both permissions

## Step 4: Testing Data Loading

### SMS Tab
- You should see a list of SMS messages
- If you see messages: ✅ SMS loading works
- If empty: Shows "No SMS messages found" (normal if no SMS exist)
- Try filtering by: All, Received, Sent, Draft

### Call Logs Tab
- You should see a list of call logs
- If you see calls: ✅ Call log loading works
- If empty: Shows "No call logs found" (normal if no history exists)
- Try filtering by: Incoming, Dialled, Missed

### Calendar Tab
- Shows "Please sign in to view calendar events" (normal without Google sign-in)
- Click **Sign In** button to authenticate with Google
- After sign-in, you can sync SMS/Calls to calendar

## Step 5: Testing Sync to Calendar

1. Sign in with Google account
2. Go to SMS or Call Logs tab
3. Click the **calendar icon** (📅) on any item
4. Or click the **Refresh icon** (🔄) at top to sync date range
5. Check your Google Calendar to verify sync

## Expected Results

| Feature | Expected Behavior |
|---------|-------------------|
| App Launch | Shows permission disclosure dialog |
| After Permission Grant | SMS and Call Log tabs show data |
| Empty Data | Shows "No messages/calls found" |
| Loading | Shows spinner while fetching data |
| Filters | Allow filtering by type (Received/Sent/Incoming/etc) |
| Calendar Sync | Creates events in Google Calendar with SMS: or Call: prefix |
| Sign Out | Clears Google account and hides sync buttons |

## Troubleshooting

### App shows "Permissions required to display data"
- Permissions were granted when? 
  - If during first launch: May need to restart app
  - Use: `adb shell pm grant` commands above

### No SMS or Call Logs appear
- Check: Do you have any SMS or call history on device?
- Check logs: `adb logcat | grep readSms` or `grep readCallLogs`
- Grant permissions again with ADB commands
- Restart the app

### Calendar sync not working
- Need: Google sign-in (click "Sign In" button)
- Need: Valid internet connection
- Check logs: `adb logcat | grep Calendar`

### App crashes on launch
- Check: Minimum API Level is 34+
- Check: Device is running Android 5.0+
- Rebuild: Clean build via Android Studio Gradle panel

## Key Changed Files
- `MainActivity.kt` - ✅ Fixed permission flow, corrected data loading
- `Models.kt` - No changes
- `AndroidManifest.xml` - No changes

## Logging Commands

To see what's happening during execution:

```bash
# Watch all logs for this app
adb logcat | grep ai_dev

# Watch specific functions
adb logcat | grep -E "(readSms|readCallLogs|Calendar|Auth)"

# Clear old logs
adb logcat -c
```

---

**Status**: April Clean Build ✅
**Ready to Test**: Yes
**Requires Rebuilding**: Yes - Click "Build" or "Run" in Android Studio

