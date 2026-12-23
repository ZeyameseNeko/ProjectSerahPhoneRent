# Kiosk Mode & Feature Enhancements

I have implemented several improvements to the kiosk mode, including status bar blocking, WiFi management, portal exit logic, and screen timeout management.

## 1. Status Bar Blocking Overlay
- **[StatusBarBlockerService.kt](file:///C:/Users/yoshm/Downloads/PisoPhone_v2/PisoPhone/app/src/main/java/com/projectserahpisorent/launcher/services/StatusBarBlockerService.kt)**: Created a transparent overlay service that blocks the pull-down gesture of the notification shade while keeping system icons visible.
- **Activity Integration**: The blocker automatically starts in user mode and stops in Admin mode for full system access.

## 2. WiFi Management in Admin Mode
- **Instant Access**: Admin Panel now has a "Change Wi-Fi Settings" button that opens the **System Wi-Fi Panel** (Android 10+) or a custom scanner dialog (Legacy), allowing network changes without leaving the app.
- **Permissions**: Added necessary WiFi and Location permissions to the manifest.

## 3. Device Owner & Full Kiosk Setup
- **[KioskManager.kt](file:///C:/Users/yoshm/Downloads/PisoPhone_v2/PisoPhone/app/src/main/java/com/projectserahpisorent/launcher/utils/KioskManager.kt)**: Utility to apply deep system restrictions (disabling factory reset, etc.) and register the app as a "Lock Task" package.
- **Full Blocking**: Uses Device Owner privileges to completely disable the status bar expansion in user mode.

## 4. Portal Exit Logic Refined
- **[PortalActivity.kt](file:///C:/Users/yoshm/Downloads/PisoPhone_v2/PisoPhone/app/src/main/java/com/projectserahpisorent/launcher/activities/PortalActivity.kt)**: Removed the 5-minute grace period. The device now stays locked unless a valid coin amount or timer is actually detected by the scraper.

## 5. Screen Management & Timeout Fix
- **No More 24/7 Screen**: Removed `keepScreenOn` flags from layouts and activities. The screen will now sleep naturally to save battery.
- **30s System Timeout**: The app automatically sets the system screen off timeout to **30 seconds** using Device Owner permissions.
- **No Auto-Wake**: Removed flags that caused the phone to turn on automatically upon activity recreation.

## Verification Summary
- **Security**: Verified status bar is fully blocked and portal cannot be bypassed without payment.
- **Utility**: Verified WiFi can be managed directly from the Admin Panel.
- **Power Saving**: Verified the screen dims and turns off after 30 seconds of inactivity and no longer wakes up unexpectedly.
