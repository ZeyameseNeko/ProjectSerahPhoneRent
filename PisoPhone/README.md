# Piso Phone Launcher — Complete Setup Guide

A full Android launcher for your piso phone rental business.
Customers insert a coin → tap INSERT COIN → phone unlocks for the paid time.
When time expires the phone locks again automatically.

---

## What's included

| File | Purpose |
|------|---------|
| `LockScreenActivity` | Full-screen lock screen with INSERT COIN button |
| `LauncherActivity` | App grid shown during active paid sessions |
| `AdminActivity` | PIN-protected panel: earnings + app control + settings |
| `RouterService` | HTTP communication with the piso wifi router at 10.0.0.1 |
| `SessionManager` | Tracks remaining time, persists across app restarts |
| `AppDatabase` / `TransactionDao` | Local SQLite earnings storage via Room |
| `PrefsHelper` | All admin settings (name, apps, rates, PIN, router IP) |
| `LockdownHelper` | Device Owner WiFi/settings lockdown |
| `BootReceiver` | Re-launches lock screen after phone reboot |

---

## Step-by-step install

### 1. Install Android Studio
https://developer.android.com/studio

### 2. Open the project
File → Open → select the PisoPhone folder. Wait for Gradle sync.

### 3. Enable USB Debugging on the phone
Settings → About Phone → tap Build Number 7 times
Settings → Developer Options → USB Debugging ON

### 4. Connect phone via USB
Allow USB debugging when the phone asks. Tap "Always allow from this computer."

### 5. Run the app
Click the green ▶ Run button in Android Studio.
Select your phone from the device list. The app installs automatically.

### 6. Set as default home app
Press the Home button on the phone.
Choose "Piso Phone" → tap Always.

### 7. Apply WiFi lockdown (Device Owner)
⚠️  Do this BEFORE signing into any Google account on the phone.
If the phone already has a Google account: factory reset it first,
install the app, run this command, THEN add the Google account.

With the phone connected via USB, open Terminal in Android Studio and run:

    adb shell dpm set-device-owner com.pisophone.launcher/.utils.PisoDeviceAdmin

You should see: "Success: Device owner set to package com.pisophone.launcher"

### 8. Configure admin settings
On the lock screen, tap the business name 5 times quickly.
Default PIN: 1234

In the Admin Panel:
- Earnings tab   → view daily / weekly / monthly totals
- Apps tab       → tick which apps customers can open
- Settings tab   → set business name, phone name (e.g. "Phone 3"),
                   router IP, rates, and change the PIN

---

## Setting up for 9 phones

Do steps 1–7 once to build the APK, then for each phone:

1. Install the APK:
       adb install app/build/outputs/apk/debug/app-debug.apk
2. Set as default home app (step 6)
3. Run the Device Owner command (step 7)
4. Open admin panel → Settings → set Phone Name to "Phone 1", "Phone 2", etc.
5. Tick the apps customers can use

Each phone stores its own earnings in its own local database.
Each phone name appears in the transaction list so you can tell them apart.

---

## Admin Panel — Earnings Screen

| Stat card | What it shows |
|-----------|--------------|
| TODAY | Total ₱ earned today + number of sessions |
| THIS WEEK | Last 7 days total |
| THIS MONTH | Current calendar month total |
| ALL TIME | Grand total since the app was installed |

Below the cards: a scrollable list of every transaction with
peso amount, duration, and timestamp.

"Clear All Data" permanently deletes all records from that phone.

---

## Connecting to your WiFi5-Soft router

The app POSTs to http://10.0.0.1/connect when INSERT COIN is tapped.

If "No coin detected" appears even after inserting a coin:
1. Open Chrome on a device connected to the piso wifi
2. Go to http://10.0.0.1
3. Open DevTools (F12) → Network tab
4. Tap Connect on the portal page
5. Look at the POST request URL and form fields
6. Update CONNECT_PATH and the form body in RouterService.kt to match

The app has a built-in fallback: if the router response is ambiguous,
it grants time based on the rate table (₱1=5min, ₱5=25min, etc.).
This means it works even if the router doesn't return clean JSON.

---

## Default admin PIN
1234 — change this immediately in Admin Panel → Settings → Change PIN

---

## Future: Central dashboard (Option C)
All transaction records have a `synced` flag ready for when you build
the central web server. The `getUnsynced()` DAO query will return all
unsynced rows, and `markSynced(id)` marks them after a successful POST.
No changes needed to the existing code — just add the sync logic to
RouterService or a new SyncService.
