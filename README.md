# Scenic Oaks Gate

A tiny native Android app that opens the Scenic Oaks neighborhood gate with one
tap, including a home-screen **widget** so you never have to open an app or hunt
for a button while driving.

It talks to the same Gate Sentry backend the official app uses. You sign in once
with the email one-time-code flow; the app stores the session token and opens the
gate with a single authenticated request.

## Download

Get the latest signed APK from the releases page:

**[Download ScenicOaksGate.apk (latest release)](https://github.com/ErrorF002/ScenicOaksGateWidget/releases/latest/download/ScenicOaksGate.apk)**

Then follow the sideloading steps below to install it.

## Features

- Passwordless email-code login (same flow as the Gate Sentry app).
- Auto-discovers your host, community, and gates after login.

## Installing (sideloading) the APK

Android blocks installing apps from outside the Play Store until you allow it.
You have two paths; pick one.

### Option A: install the APK file directly (no computer)

1. Copy `ScenicOaksGate.apk` to the phone (download it, or transfer by cable,
   Drive, email to yourself, etc.).
2. Open it with the Files app or your browser's downloads.
3. Android will warn that this source isn't allowed to install apps. Tap
   **Settings** on that prompt, then enable **Allow from this source** for the
   app you're installing from (Files, Chrome, etc.). On older Android this
   setting is **Settings > Security > Install unknown apps** (or "Unknown
   sources").
4. Go back and tap **Install**. You can turn the permission back off afterward.

### Option B: install over adb (with a computer)

1. Enable **Developer options**: Settings > **About phone**, tap **Build number**
   seven times (on Samsung it's under About phone > Software information). Enter
   your PIN when asked.
2. Open the new **Developer options** menu (Settings > System > Developer options
   on Pixel; at the bottom of Settings on Samsung).
3. Turn on **USB debugging** (cable) or **Wireless debugging** (same Wi-Fi).
4. From the computer:
   ```bash
   adb install -r ScenicOaksGate.apk
   ```
   Approve the "Allow debugging" prompt on the phone the first time.

Developer mode is only needed for Option B. For everyday installing of a built
APK, Option A is enough.

## Add the widget

Long-press the home screen > Widgets > Scenic Oaks Gate. Two sizes are offered,
**Open Gate (1x1)** and **Open Gate (2x2)**; drag either onto the home screen.
One tap opens the gate, with a success/failure toast.

## Notes

- The session token is a Parse revocable session; it does not expire on a timer
  but dies if you log out in the official app or an admin revokes sessions. Just
  sign in again in this app to refresh it.
- Debug-signed for personal sideloading, not for Play Store distribution.
