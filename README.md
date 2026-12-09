# Scenic Oaks Gate

A tiny native Android app that opens the Scenic Oaks neighborhood gate with one
tap, including a home-screen **widget** so you never have to open an app or hunt
for a button while driving.

It talks to the same Gate Sentry backend the official app uses. You sign in once
with the email one-time-code flow; the app stores the session token and opens the
gate with a single authenticated request.

## Features

- Passwordless email-code login (same flow as the Gate Sentry app).
- Auto-discovers your host, community, and gates after login.
- Main screen lists your gates with an Open button each.
- Home-screen widget: one tap opens your chosen gate, with a success/failure toast.

## How it works

Opening a gate is a single request:

```
POST https://gatesentry.herokuapp.com/solo/v2
Content-Type: application/json

{"communityId": "...", "hostId": "...", "userId": "...",
 "sessionToken": "...", "gateId": <n>, "triggerType": "key"}
```

Login uses `/auth/verify/request` (emails a code) and `/auth/verify/confirm`
(returns a session token). Account details are read from the Parse REST API.
No personal credentials are committed to this repo; everything is entered at
runtime and stored in the app's private storage.

## Build

No Gradle required. Needs the Android SDK build-tools, a platform (android-34),
and JDK 17 (the bundled `d8` does not run on JDK 25).

```bash
export JAVA_HOME=/path/to/jdk-17
bash build.sh
# -> build/ScenicOaksGate.apk  (debug-signed)
```

Install:

```bash
adb install -r build/ScenicOaksGate.apk
```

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

Long-press the home screen > Widgets > Scenic Oaks Gate > drag it out. In the app,
tap the star next to the gate you want the widget to control.

## Notes

- The session token is a Parse revocable session; it does not expire on a timer
  but dies if you log out in the official app or an admin revokes sessions. Just
  sign in again in this app to refresh it.
- Debug-signed for personal sideloading, not for Play Store distribution.
